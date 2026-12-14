function Importar-AmbienteChamado([string]$Arquivo) {
    if(-not (Test-Path -LiteralPath $Arquivo)){return}
    foreach($linha in Get-Content -LiteralPath $Arquivo -Encoding UTF8){
        if($linha -match '^\s*([A-Z][A-Z0-9_]*)=(.*)$'){
            $nome=$Matches[1];$valor=$Matches[2].Trim()
            if($valor.Length -ge 2 -and $valor.StartsWith('"') -and $valor.EndsWith('"')){$valor=$valor.Substring(1,$valor.Length-2)}
            if(-not [Environment]::GetEnvironmentVariable($nome,'Process')){[Environment]::SetEnvironmentVariable($nome,$valor,'Process')}
        }
    }
}
