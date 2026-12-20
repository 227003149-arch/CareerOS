function Confirm-HistoryCount([string]$Summary,[int]$Expected) {
    # Linux Gitleaks can put ANSI color sequences immediately before the digits.
    $plain=$Summary -replace '\x1b\[[0-9;]*m',''
    $counts=[regex]::Matches($plain,'\b(\d+) commits? scanned\b')
    if ($Expected -lt 1 -or $counts.Count -ne 1 -or $counts[0].Groups[1].Value -cne [string]$Expected) {
        throw 'Incomplete Git scan'
    }
}
