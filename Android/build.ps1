$ErrorActionPreference = 'Stop'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$HOME\AppData\Local\Android\Sdk" }
$gradle = Join-Path $PSScriptRoot '..\build-tools-temp\gradle-8.7\bin\gradle.bat'
if (!(Test-Path -LiteralPath $gradle)) {
    $gradle = (Get-ChildItem "$HOME\.gradle\wrapper\dists\gradle-8.7-bin" -Recurse -Filter gradle.bat -ErrorAction SilentlyContinue | Select-Object -First 1).FullName
}
if (!$gradle) { $gradle = (Get-Command gradle -ErrorAction Stop).Source }
if (!$env:JAVA_HOME -and (Test-Path 'C:\Program Files\Android\Android Studio\jbr\bin\java.exe')) {
    $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
}
if (!$env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME = Join-Path $PSScriptRoot '..\.gradle-build' }
& $gradle --project-dir $PSScriptRoot assembleWinterDebug
if ($LASTEXITCODE -ne 0) { throw 'Android build failed' }
Copy-Item -LiteralPath "$PSScriptRoot\build\outputs\apk\winter\debug\Hippo-winter-debug.apk" -Destination "$PSScriptRoot\Hippo.apk" -Force
