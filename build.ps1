param([string]$Root = "$env:APPDATA\ModrinthApp", [string]$Profile = 'Fabric 26.3')
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$instance = Join-Path $Root "profiles\$Profile"
$axiom = (Get-Item "$instance\mods\Axiom-6.2.1-for-MC26.3.jar").FullName
$game = (Get-ChildItem "$Root\meta\versions\26.3-*\26.3-*.jar" | Select-Object -Last 1).FullName
$api = (Get-ChildItem "$instance\.fabric\processedMods\*axiomclientapi-unobf-*.jar" | Select-Object -Last 1).FullName
$libs = Get-ChildItem "$Root\meta\libraries" -Recurse -Filter '*.jar' | Where-Object Name -Match '^(sponge-mixin-0.17.5|fabric-loader-0.20.1|asm-9\.|fastutil-8.5.18|joml-1.10.9|guava-33.6|datafixerupper-10|brigadier-1.3|slf4j-api-2|jspecify-)'
$asm = Get-ChildItem "$Root\meta\libraries\org\ow2\asm\asm-tree" -Recurse -Filter '*.jar'
$modules = Get-ChildItem "$instance\.fabric\processedMods\*fabric*.jar"
$classpath = (@($axiom,$game,$api) + $libs.FullName + $asm.FullName + $modules.FullName) -join ';'
$classes = 'work/classes-' + [guid]::NewGuid().ToString('N')
New-Item -Type Directory -Path $classes,outputs -Force | Out-Null
$sources = (Get-ChildItem src -Filter '*.java' -Recurse).FullName
& javac -encoding UTF-8 -proc:none --release 25 -cp $classpath -d $classes $sources
if ($LASTEXITCODE) { throw 'Compile failed' }
& jar --create --file outputs/multi-box-0.5.3-mc26.3.jar -C $classes . -C resources .
if ($LASTEXITCODE) { throw 'Packaging failed' }
