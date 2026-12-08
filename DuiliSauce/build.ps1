param(
    [string]$Jdk = 'C:/Program Files/Java/jdk-25',
    [string]$SpigotApi = "$env:USERPROFILE/.m2/repository/org/spigotmc/spigot-api/26.2-R0.1-SNAPSHOT/spigot-api-26.2-R0.1-SNAPSHOT-shaded.jar"
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$classes = Join-Path $root 'build/classes'
$dist = Join-Path $root 'dist'
if (!(Test-Path -LiteralPath $SpigotApi -PathType Leaf)) {
    throw "Spigot API not found at $SpigotApi. Supply -SpigotApi for an installed 26.2 shaded API JAR."
}

python (Join-Path $root 'packs/build_packs.py')
if ($LASTEXITCODE -ne 0) { throw 'Resource pack build failed.' }
New-Item -ItemType Directory -Force $classes | Out-Null
$source = Join-Path $root 'src/main/java/top/luotiany1/duilisauce/DuiliSauce.java'
& "$Jdk/bin/javac.exe" --release 25 -encoding UTF-8 -classpath $SpigotApi -d $classes $source
if ($LASTEXITCODE -ne 0) { throw 'Plugin compilation failed.' }
$jar = Join-Path $dist 'DuiliSauce-0.1.1.jar'
& "$Jdk/bin/jar.exe" --create --file $jar --date 2000-01-01T00:00:00Z -C $classes . -C (Join-Path $root 'src/main/resources') . -C $dist resource-pack.sha1
if ($LASTEXITCODE -ne 0) { throw 'Plugin packaging failed.' }

$files = 'DuiliSauce-0.1.1.jar', 'DuiliSauce-0.1.0-java.zip', 'duili-sauce.mcpack', 'duili-sauce.json'
$checksums = foreach ($file in $files) {
    $sha256 = (Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $dist $file)).Hash.ToLowerInvariant()
    "$sha256  $file"
}
$checksums | Set-Content -Encoding ascii -LiteralPath (Join-Path $dist 'SHA256SUMS.txt')
Get-Content -LiteralPath (Join-Path $dist 'SHA256SUMS.txt')
