param([ValidateSet('dev','demo','showcase','prod')][string]$Perfil='dev',[ValidateRange(1024,65535)][int]$Porta=8080,[switch]$Console)
$ErrorActionPreference='Stop'
$utf8Chamado=New-Object Text.UTF8Encoding($false)
[Console]::InputEncoding=$utf8Chamado
[Console]::OutputEncoding=$utf8Chamado
$OutputEncoding=$utf8Chamado
chcp.com 65001 > $null
Set-Location $PSScriptRoot
. (Join-Path $PSScriptRoot 'ambiente.ps1')
Importar-AmbienteChamado (Join-Path $PSScriptRoot '.env')
$env:DEBUG='false'
$javaChamado=if(Test-Path 'runtime/bin/java.exe'){Join-Path $PSScriptRoot 'runtime/bin/java.exe'}elseif($env:JAVA_HOME){Join-Path $env:JAVA_HOME 'bin/java.exe'}else{'java'}
$parametros=@("--spring.profiles.active=$Perfil","--server.port=$Porta")
if($Console){$parametros+='--console'}else{Write-Host "ChamadoTI: http://127.0.0.1:$Porta — mantenha este terminal aberto. Ctrl+C encerra."}
& $javaChamado -Xms32m -Xmx256m '-Dfile.encoding=UTF-8' -jar ChamadoTI.jar @parametros
exit $LASTEXITCODE
