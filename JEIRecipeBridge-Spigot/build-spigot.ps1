param(
    [Parameter(Mandatory)][string]$SpigotBundlerDirectory,
    [Parameter(Mandatory)][string]$ViaVersionJar,
    [ValidateSet('26.2','26.3')][string]$Minecraft = '26.2',
    [string]$Fabric26_3Payload,
    [string]$Jdk = 'C:/Program Files/Java/jdk-25'
)

$ErrorActionPreference = 'Stop'
$bundler = (Resolve-Path -LiteralPath $SpigotBundlerDirectory).Path
$server = Join-Path $bundler "versions/spigot-$Minecraft-R0.1-SNAPSHOT.jar"
if (!(Test-Path -LiteralPath $server -PathType Leaf)) {
    throw 'Run Spigot 26.2 once to unpack its version JAR and libraries.'
}

$build = Join-Path $PSScriptRoot "build/spigot-$Minecraft"
$classes = Join-Path $build 'classes'
New-Item -ItemType Directory -Force $classes | Out-Null
$libraries = @(Get-ChildItem -LiteralPath (Join-Path $bundler 'libraries') -Filter '*.jar' -Recurse -File)
$classpath = (@($server, (Resolve-Path -LiteralPath $ViaVersionJar).Path) + @($libraries.FullName)) -join ';'
function Quote-JavaPath([string]$Value) {
    '"' + $Value.Replace('\', '/') + '"'
}
$argsFile = Join-Path $build 'javac.args'
$compileArgs = @('--release', '25', '-encoding', 'UTF-8', '-d', (Quote-JavaPath $classes), '-cp',
    (Quote-JavaPath $classpath))
$compileArgs += Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src/main/java') -Recurse -File -Filter '*.java' |
    ForEach-Object { Quote-JavaPath $_.FullName }
[IO.File]::WriteAllLines($argsFile, $compileArgs)
& "$Jdk/bin/javac.exe" ('@' + $argsFile)
if ($LASTEXITCODE -ne 0) { throw 'Spigot compile failed.' }

$metadata = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'src/main/resources/plugin.yml') -Raw
$metadata.Replace('${plugin_version}', '2.0.1-spigot') |
    Set-Content -LiteralPath (Join-Path $build 'plugin.yml') -Encoding utf8
$jar = Join-Path $build 'JEI-Recipe-Bridge-2.0.1-spigot.jar'
$extra = @()
if ($Fabric26_3Payload) {
    Copy-Item -LiteralPath $Fabric26_3Payload -Destination (Join-Path $build 'fabric-26.3.bin') -Force
    Copy-Item -LiteralPath "$Fabric26_3Payload.recipes" -Destination (Join-Path $build 'fabric-26.3.bin.recipes') -Force
    $extra = @('-C', $build, 'fabric-26.3.bin', '-C', $build, 'fabric-26.3.bin.recipes')
}
& "$Jdk/bin/jar.exe" --create --file $jar --date 2000-01-01T00:00:00Z -C $classes . -C $build plugin.yml -C $PSScriptRoot LICENSE @extra
if ($LASTEXITCODE -ne 0) { throw 'Spigot packaging failed.' }
Get-FileHash -LiteralPath $jar -Algorithm SHA256
