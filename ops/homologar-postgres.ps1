param([switch]$ManterBanco)
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..')
if(-not (Test-Path 'target/chamadoti-1.0.0.jar')){throw 'Compile primeiro com executar.ps1 -SomenteCompilar.'}
New-Item -ItemType Directory -Force '.tools' | Out-Null
if(-not (Test-Path '.tools/homolog.env')){
    $bytesChamado=New-Object byte[] 32
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytesChamado)
    $senhaChamado=[Convert]::ToBase64String($bytesChamado)
    [IO.File]::WriteAllText((Join-Path (Get-Location) '.tools/homolog.env'),"DB_NAME=chamadoti_homolog`nDB_PORT=25432`nDB_USER=chamadoti`nDB_PASSWORD=$senhaChamado`n",(New-Object Text.UTF8Encoding($false)))
}
& docker compose --project-name chamadoti-homolog --env-file .tools/homolog.env up -d --wait
if($LASTEXITCODE -ne 0){throw 'PostgreSQL indisponível. Confira se o Docker Desktop está iniciado.'}
$resultadoChamado=1
try{& node test/postgres/homologar.cjs;$resultadoChamado=$LASTEXITCODE;if($resultadoChamado -eq 0){& node test/postgres/indicadores.cjs;$resultadoChamado=$LASTEXITCODE}}
finally{if(-not $ManterBanco){& docker compose --project-name chamadoti-homolog --env-file .tools/homolog.env stop}}
exit $resultadoChamado
