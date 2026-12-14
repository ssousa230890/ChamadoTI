param([ValidateSet('dev','prod')][string]$Perfil='dev',[string]$Base=$PSScriptRoot)
$ErrorActionPreference='Stop'
if ((Test-Path (Join-Path $Base '../pom.xml')) -and -not (Test-Path (Join-Path $Base 'ChamadoTI.jar'))) {$Base=(Resolve-Path (Join-Path $Base '..')).Path}
$Base=(Resolve-Path -LiteralPath $Base).Path
$destino=Join-Path $Base 'backups'
New-Item -ItemType Directory -Force -Path $destino | Out-Null
$nome='chamadoti-'+(Get-Date -Format 'yyyyMMdd-HHmmss')
if($Perfil -eq 'dev'){
    $origem=Join-Path $Base 'dados/chamadoti_db.mv.db'
    # O acesso exclusivo impede criar uma cópia inconsistente de um H2 em execução.
    $entrada=[IO.File]::Open($origem,[IO.FileMode]::Open,[IO.FileAccess]::Read,[IO.FileShare]::None)
    try{$saida=[IO.File]::Create((Join-Path $destino "$nome.mv.db"));try{$entrada.CopyTo($saida)}finally{$saida.Dispose()}}finally{$entrada.Dispose()}
    Write-Host "Backup H2 concluído: $destino/$nome.mv.db"
}else{
    Push-Location $Base
    try{
        & docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f /tmp/chamadoti-backup.dump'
        if($LASTEXITCODE -ne 0){throw 'pg_dump falhou.'}
        & docker compose cp postgres:/tmp/chamadoti-backup.dump (Join-Path $destino "$nome.dump")
        if($LASTEXITCODE -ne 0){throw 'Cópia do dump falhou.'}
        Write-Host "Backup PostgreSQL concluído: $destino/$nome.dump"
    }finally{Pop-Location}
}
