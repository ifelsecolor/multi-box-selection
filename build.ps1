$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$cache = New-Item -ItemType Directory -Force work/deps
$classes = New-Item -ItemType Directory -Path "work/classes-$([guid]::NewGuid().ToString('N'))"
New-Item -ItemType Directory -Force outputs | Out-Null

function Expand-Library($File, $Pattern) {
    $archive = [IO.Compression.ZipFile]::OpenRead($File)
    try {
        $entry = @($archive.Entries | Where-Object FullName -Like "META-INF/jars/$Pattern")
        if ($entry.Count -ne 1) { throw "Expected one $Pattern in $File" }
        $path = Join-Path $cache $entry[0].Name
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry[0], $path, $true)
        $path
    } finally { $archive.Dispose() }
}

$libraries = foreach ($line in Get-Content tools/dependencies.lock) {
    $hash, $url = $line.Split(' ')
    $name = [Uri]::UnescapeDataString(([Uri]$url).Segments[-1])
    $path = Join-Path $cache $name
    if (!(Test-Path -LiteralPath $path) -or (Get-FileHash $path).Hash -ne $hash) {
        Invoke-WebRequest $url -OutFile $path
        if ((Get-FileHash $path).Hash -ne $hash) { throw "Checksum mismatch: $name" }
    }
    if ($name -like 'Axiom-*') { Expand-Library $path 'axiomclientapi-unobf.jar' }
    if ($name -like 'fabric-api-*') { Expand-Library $path 'fabric-block-getter-api-v2-*.jar' }
    $path
}

$classpath = $libraries -join [IO.Path]::PathSeparator
$sources = (Get-ChildItem src -Filter '*.java' -Recurse).FullName
& javac -encoding UTF-8 -proc:none --release 21 -cp $classpath -d $classes.FullName $sources
if ($LASTEXITCODE) { throw 'Compile failed' }
$asm = $libraries | Where-Object { (Split-Path $_ -Leaf) -like 'asm-*' }
& java -cp ($asm -join [IO.Path]::PathSeparator) tools/Legacy.java $classes.FullName
if ($LASTEXITCODE) { throw 'Intermediary remap failed' }
$version = (Get-Content resources/fabric.mod.json -Raw | ConvertFrom-Json).version
& jar --create --file "outputs/multi-box-$version.jar" --date=2020-01-01T00:00:00Z -C $classes.FullName . -C resources .
if ($LASTEXITCODE) { throw 'Packaging failed' }
