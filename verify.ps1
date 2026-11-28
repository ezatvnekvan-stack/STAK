param(
    [switch]$SkipTests,
    [switch]$Install,
    [switch]$Offline
)
# Developer verification loop for STAK: unit tests + preview APK, no signing or cloud config.
# Release exports stay in build-update.ps1 (certificate pinning, cloud validation).
$ErrorActionPreference='Stop'
$projectRoot=$PSScriptRoot
if(-not $env:JAVA_HOME){
    foreach($candidate in @('C:\Java\jdk-17.0.21.1+2',(Join-Path $env:ProgramFiles 'Android/Android Studio/jbr'))){
        if(Test-Path -LiteralPath $candidate){$env:JAVA_HOME=$candidate;break}
    }
}
if(-not $env:JAVA_HOME){throw 'Install JDK 17+ or Android Studio and set JAVA_HOME.'}
if(-not $env:ANDROID_HOME){
    if($env:ANDROID_SDK_ROOT){$env:ANDROID_HOME=$env:ANDROID_SDK_ROOT}
    elseif(Test-Path -LiteralPath 'G:\Android\sdk'){$env:ANDROID_HOME='G:\Android\sdk'}
    else{$env:ANDROID_HOME=Join-Path $env:LOCALAPPDATA 'Android/Sdk'}
}
$gradle=Join-Path $projectRoot 'gradlew.bat'
$tasks=@()
if(-not $SkipTests){$tasks+=@(':app:testPreviewUnitTest')}
$tasks+=@(':app:assemblePreview')
$options=@('--console=plain')
if($Offline){$options+='--offline'}
Push-Location $projectRoot
try{
    & $gradle @tasks @options
    if($LASTEXITCODE -ne 0){throw 'Gradle verification failed.'}

    $appGradle=Get-Content -LiteralPath (Join-Path $projectRoot 'app/build.gradle.kts') -Raw
    $versionCode=[int]([regex]::Match($appGradle,'versionCode\s*=\s*(\d+)').Groups[1].Value)
    $versionName=[regex]::Match($appGradle,'versionName\s*=\s*"([^"]+)"').Groups[1].Value

    if(-not $SkipTests){
        $results=Join-Path $projectRoot 'app/build/test-results/testPreviewUnitTest'
        if(Test-Path -LiteralPath $results){
            $total=0;$failures=0;$errors=0;$skipped=0
            Get-ChildItem -LiteralPath $results -Filter *.xml -Recurse | ForEach-Object{
                $suite=([xml](Get-Content -LiteralPath $_.FullName)).testsuite
                $total+=[int]$suite.tests;$failures+=[int]$suite.failures;$errors+=[int]$suite.errors;$skipped+=[int]$suite.skipped
            }
            Write-Host ("Tests: {0} total, {1} failures, {2} errors, {3} skipped" -f $total,$failures,$errors,$skipped)
            if($failures -gt 0 -or $errors -gt 0){throw 'Unit tests failed.'}
        }
    }

    $apk=Join-Path $projectRoot 'app/build/outputs/apk/preview/app-preview.apk'
    if(-not (Test-Path -LiteralPath $apk)){throw 'Preview APK was not produced.'}
    $size=[math]::Round((Get-Item -LiteralPath $apk).Length/1000000,2)
    $sha=(Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash
    Write-Host ("APK: {0} ({1} MB, {2} {3})" -f $apk,$size,$versionName,"code$versionCode")
    Write-Host "SHA-256: $sha"

    $changelog=Join-Path $projectRoot 'CHANGELOG.md'
    if(Test-Path -LiteralPath $changelog){
        $heading=(Get-Content -LiteralPath $changelog -TotalCount 1)
        $match=[regex]::Match($heading,'^#\s+(\S+)\s+\(code(\d+)\)')
        if($match.Success -and ([int]$match.Groups[2].Value -ne $versionCode -or $match.Groups[1].Value -ne $versionName)){
            Write-Warning ("CHANGELOG is out of sync: top entry is {0} (code{1}), build is {2} (code{3})." -f $match.Groups[1].Value,$match.Groups[2].Value,$versionName,$versionCode)
        }
    }

    if($Install){
        $adb=Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
        if(-not (Test-Path -LiteralPath $adb)){throw 'adb not found in ANDROID_HOME.'}
        & $adb install -r $apk
        if($LASTEXITCODE -ne 0){throw 'APK install failed.'}
        Write-Host 'Installed on the connected device.'
    }
}finally{Pop-Location}
