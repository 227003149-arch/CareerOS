function Get-ServiceProblems($Service,[string]$Owner,[string]$Repository) {
    $details=$Service.serviceDetails
    $docker=$details.envSpecificDetails
    $facts=[ordered]@{
        Identity=($Service.id -cmatch '^srv-[a-z0-9]+$' -and $Service.ownerId -ceq $Owner -and $Service.type -ceq 'web_service')
        Name=($Service.name -match '^careeros(-[a-z0-9-]+)?$')
        Repository=(($Service.repo -replace '[.]git$','') -eq $Repository)
        Main=($Service.branch -ceq 'main')
        Free=($details.plan -ceq 'free' -and !$details.disk)
        Singapore=($details.region -ceq 'singapore')
        Docker=($details.runtime -ceq 'docker' -and !$docker.dockerCommand)
        Root=($Service.rootDir -cmatch '^(?:[.]/)?backend/?$')
        Context=($docker.dockerContext -cin '.','./')
        Dockerfile=($docker.dockerfilePath -cin './Dockerfile','Dockerfile')
        Manual=($Service.autoDeployTrigger -ceq 'off' -or (!$Service.autoDeployTrigger -and $Service.autoDeploy -ceq 'no'))
        Health=($details.healthCheckPath -ceq '/actuator/health')
        Origin=($details.url -cmatch '^https://careeros-[a-z0-9-]+[.]onrender[.]com$')
    }
    $facts.Keys | Where-Object { !$facts[$_] }
}
