#Requires -Version 7.4
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$root=Split-Path $PSScriptRoot
$target=Join-Path $root 'backend/target'
$tests=Get-ChildItem "$target/surefire-reports/TEST-*.xml"
$java=0
foreach ($test in $tests) {
    $suite=([xml](Get-Content $test -Raw)).testsuite
    if (!$suite -or [int]$suite.tests -lt 1 -or [int]$suite.failures -or [int]$suite.errors -or [int]$suite.skipped) {
        throw 'Java test failed, skipped or empty'
    }
    $java+=[int]$suite.tests
}
# The explicit live Jobicy probe is intentionally outside automated regression.
$expected=Get-ChildItem "$root/backend/src/test/java" -Recurse -File | Where-Object Name -Match '(Tests?|IT|PgvectorCheck)\.java$'
foreach ($file in $expected) {
    if (!($tests.Name -like "*.$($file.BaseName).xml")) { throw "Missing Java suite $($file.BaseName)" }
}
if ($java -lt 60) { throw 'Incomplete Java regression' }
$ui=Get-Content "$target/vitest.json" -Raw | ConvertFrom-Json -Depth 100
if (!$ui.success -or $ui.numPassedTests -lt 64 -or $ui.numPassedTests -ne $ui.numTotalTests) { throw 'Incomplete frontend suite' }
$browser=0
foreach ($run in 'native','vector') {
    $summary=(Get-Content "$target/$run-edge.json" -Raw | ConvertFrom-Json -Depth 100).stats
    $minimum=if ($run -eq 'native') { 10 } else { 1 }
    if ($summary.expected -lt $minimum -or $summary.skipped -or $summary.flaky -or $summary.unexpected) { throw "Incomplete $run browser suite" }
    $browser+=$summary.expected
}
Write-Output "Passed $java Java tests, $($ui.numPassedTests) UI tests and $browser Edge journeys (vector journey nested in Java)."
if (!(Get-Item "$target/jacoco.exec").Length) { throw 'Missing JaCoCo execution data' }
mvn.cmd -B -ntp -o -f "$root/backend/pom.xml" jacoco:report jacoco:check@regression
$report=([xml](Get-Content "$target/site/jacoco/jacoco.xml" -Raw)).report
function Confirm-Threshold($name,$covered,$total) {
    if ($total -le 0 -or $covered -gt $total -or $covered / $total -lt 0.8) { throw "Coverage below 80% or missing for $name" }
    Write-Output "$name $covered/$total ($([math]::Round(100*$covered/$total,2))%)"
}
foreach ($type in 'LINE','BRANCH') {
    $counter=$report.counter | Where-Object type -eq $type
    Confirm-Threshold "Java $type" ([int]$counter.covered) ([int]$counter.covered+[int]$counter.missed)
}
foreach ($package in $report.package | Where-Object name -like 'com/careeros/*') {
    $lines=$package.counter | Where-Object type -eq LINE
    Confirm-Threshold $package.name ([int]$lines.covered) ([int]$lines.covered+[int]$lines.missed)
}
$coverage=(Get-Content "$root/frontend/coverage/coverage-summary.json" -Raw | ConvertFrom-Json -AsHashtable).total
foreach ($metric in 'lines','branches','functions','statements') {
    Confirm-Threshold "React $metric" $coverage[$metric].covered $coverage[$metric].total
}
