param(
    [switch]$SomenteCompilar,
    [switch]$Console,
    [switch]$ImportarLegado,
    [switch]$Empacotar,
    [ValidateSet('dev', 'local', 'demo', 'showcase', 'prod')][string]$Perfil = 'dev',
    [ValidateRange(1024, 65535)][int]$Porta = 8080
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
Set-Location $PSScriptRoot
. (Join-Path $PSScriptRoot 'ops/ambiente.ps1')
Importar-AmbienteChamado (Join-Path $PSScriptRoot '.env')
$utf8 = New-Object System.Text.UTF8Encoding($false)
[Console]::InputEncoding = $utf8
[Console]::OutputEncoding = $utf8
$OutputEncoding = $utf8
chcp.com 65001 > $null
if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME/bin/javac.exe")) {
    $jdkLocal = Join-Path $env:LOCALAPPDATA 'Java/jdk-21'
    if (Test-Path "$jdkLocal/bin/javac.exe") { $env:JAVA_HOME = $jdkLocal }
    else { throw 'Configure JAVA_HOME com o caminho de um JDK 21.' }
}
$env:MAVEN_OPTS = '-Xms32m -Xmx192m -XX:+UseSerialGC'
$env:DEBUG = 'false'
$release = Get-Content (Join-Path $env:JAVA_HOME 'release') -Raw
if ($release -notmatch 'JAVA_VERSION="21[.]') { throw 'Este projeto requer JDK 21. Ajuste JAVA_HOME.' }
$mavenLocal = Join-Path $PSScriptRoot '.tools/apache-maven-3.9.11/bin/mvn.cmd'
if (-not (Test-Path $mavenLocal)) {
    New-Item -ItemType Directory -Force '.tools' | Out-Null
    $url = 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip'
    Invoke-WebRequest $url -OutFile '.tools/maven.zip' -UseBasicParsing
    $hashEsperado = (Invoke-WebRequest "$url.sha512" -UseBasicParsing).Content.Trim().Split(' ')[0]
    if ((Get-FileHash '.tools/maven.zip' -Algorithm SHA512).Hash -ne $hashEsperado) { throw 'Hash do Maven invalido.' }
    Expand-Archive '.tools/maven.zip' -DestinationPath '.tools' -Force
}
& $mavenLocal -B clean package
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($Empacotar) {
    $idPacoteChamado = [Guid]::NewGuid().ToString('N')
    $raizPacoteChamado = Join-Path $PSScriptRoot ('.tools/empacotar-' + $idPacoteChamado)
    $montagemChamado = Join-Path $raizPacoteChamado 'ChamadoTI'
    $destinoChamado = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'dist/ChamadoTI'))
    $raizDistChamado = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'dist'))
    $raizToolsChamado = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '.tools'))
    if (-not $destinoChamado.StartsWith($raizDistChamado + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase) -or
        -not ([IO.Path]::GetFullPath($montagemChamado)).StartsWith($raizToolsChamado + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) {
        throw 'Destino de empacotamento fora das pastas previstas.'
    }
    New-Item -ItemType Directory -Force -Path $montagemChamado | Out-Null
    New-Item -ItemType Directory -Force -Path $raizDistChamado | Out-Null
    Copy-Item -LiteralPath 'target/chamadoti-1.0.0.jar' -Destination (Join-Path $montagemChamado 'ChamadoTI.jar')
    foreach ($arquivoChamado in @('iniciar.ps1','iniciar.cmd','iniciar.sh','ambiente.ps1','backup.ps1','LEIA-ME.txt')) {
        Copy-Item -LiteralPath (Join-Path 'ops' $arquivoChamado) -Destination $montagemChamado
    }
    foreach ($arquivoChamado in @('.env.example','docker-compose.yml','README.md')) {
        Copy-Item -LiteralPath $arquivoChamado -Destination $montagemChamado
    }
    & "$env:JAVA_HOME/bin/jlink.exe" --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.charsets,jdk.zipfs,jdk.management,jdk.naming.dns --strip-debug --no-header-files --no-man-pages --compress=2 --output (Join-Path $montagemChamado 'runtime')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $zipChamado = Join-Path $raizPacoteChamado 'ChamadoTI-Windows.zip'
    Compress-Archive -Path $montagemChamado -DestinationPath $zipChamado
    # Somente a montagem limpa entra no ZIP. Uma distribui??o j? utilizada ? preservada.
    if (Test-Path -LiteralPath $destinoChamado) {
        $anteriorChamado = Join-Path $raizDistChamado ('ChamadoTI-anterior-' + $idPacoteChamado)
        if (-not ([IO.Path]::GetFullPath($anteriorChamado)).StartsWith($raizDistChamado + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) { throw 'Destino de preserva??o inv?lido.' }
        Move-Item -LiteralPath $destinoChamado -Destination $anteriorChamado
    }
    Move-Item -LiteralPath $montagemChamado -Destination $destinoChamado
    Move-Item -LiteralPath $zipChamado -Destination (Join-Path $raizDistChamado 'ChamadoTI-Windows.zip') -Force
    Write-Host "Pacote gerado: $destinoChamado e dist/ChamadoTI-Windows.zip. Nenhum dado local foi copiado."
    exit 0
}
if (-not $SomenteCompilar) {
    $perfilEfetivoChamado = if ($Perfil -eq 'local') { 'dev' } else { $Perfil }
    $parametros = @("--server.port=$Porta", "--spring.profiles.active=$perfilEfetivoChamado")
    if ($Console) { $parametros += '--console' }
    if ($ImportarLegado) { $parametros += '--chamadoti.importacao.habilitada=true'; if ($perfilEfetivoChamado -ne 'prod') { $parametros += '--spring.flyway.locations=classpath:db/migration,classpath:db/demo' } }
    if (-not $Console) { Write-Host "Abra http://127.0.0.1:$Porta no navegador. Ctrl+C encerra o servidor." }
    & "$env:JAVA_HOME/bin/java.exe" -Xms32m -Xmx192m -XX:+UseSerialGC '-Dfile.encoding=UTF-8' -jar target/chamadoti-1.0.0.jar @parametros
    exit $LASTEXITCODE
}
