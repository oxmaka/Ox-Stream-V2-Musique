param($Tools="$env:TEMP\OxBuild17")
$ErrorActionPreference='Stop'
$env:JAVA_HOME=(Get-ChildItem "$Tools\jdk-21*" -Directory|Select-Object -First 1).FullName
$env:ANDROID_HOME="$Tools\sdk"
$env:ANDROID_USER_HOME="$Tools\android-home"
$env:GRADLE_USER_HOME="$Tools\gradle-home"
$bt="$env:ANDROID_HOME\build-tools\35.0.0"

$tmp=Join-Path $Tools ('oxv21-'+[guid]::NewGuid())
$env:Path="$env:JAVA_HOME\bin;$bt;$env:Path"
function Check-NativeResult($Step){if($LASTEXITCODE -ne 0){throw "$Step ($LASTEXITCODE)"}}
function Sign-OxPackage($InputFile,$Name,$Package){
    $dir="$PSScriptRoot\..\signature"
    $key="$dir\ox-v2.p12"
    $secret="$dir\secret.dpapi"
    if(!(Test-Path $secret)){
        if(Test-Path $key){throw 'Mot de passe Windows absent. Conserver la clé existante.'}
        $raw=[byte[]]::new(36)
        [Security.Cryptography.RandomNumberGenerator]::Fill($raw)
        [Convert]::ToBase64String($raw) | ConvertTo-SecureString -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath $secret
    }
    $password=Get-Content $secret | ConvertTo-SecureString
    try {
        $env:OX_LOCAL_PASS=[Net.NetworkCredential]::new('', $password).Password
        if(!(Test-Path $key)){
            & keytool.exe -genkeypair -storetype PKCS12 -keystore $key -storepass:env OX_LOCAL_PASS -keyalg RSA -keysize 3072 -validity 10000 -alias oxv2 -dname 'CN=Ox Stream V2'
            Check-NativeResult 'Création de la clé'
        }
        $dest="$tmp\$Name.apk"
        & zipalign.exe -f -P 16 4 $InputFile "build\$Name-aligned.apk"
        Check-NativeResult 'Alignement'
        & apksigner.bat sign --ks $key --ks-pass env:OX_LOCAL_PASS --ks-key-alias oxv2 --v4-signing-enabled false --out $dest "build\$Name-aligned.apk"
        Check-NativeResult 'Signature'
    } finally { $env:OX_LOCAL_PASS=$null }
    & apksigner.bat verify --verbose --print-certs $dest
    Check-NativeResult 'Certificat'
    & zipalign.exe -c -P 16 4 $dest
    Check-NativeResult 'Vérification alignement'
    $info=& aapt.exe dump badging $dest
    Check-NativeResult 'Lecture du manifeste'
    if(!($info -match "^package: .*versionName='[0-9]{1,4}\.[0-9]{1,4}\.[0-9]{1,4}'")){
        throw 'Le système de mise à jour exige une version Android en trois parties (ex. 2.22.0).'
    }
    $info | Select-String '^package:|^application:|^launchable-activity:|^leanback-launchable-activity:'
    if(!($info -match "^package: name='$Package' ") -or !($info -match "^application-label:'Ox Stream V2") -or !($info -match '^leanback-launchable-activity:') -or ($info -match '^application-debuggable')){ throw 'Manifeste incorrect' }
    Copy-Item -LiteralPath $dest -Destination "$PSScriptRoot\..\livraison55\$Name.apk" -Force
}
Push-Location $PSScriptRoot
try{
    New-Item -ItemType Directory -Force build,..\livraison55,..\signature,"$tmp\app" | Out-Null
    $jars="$Tools\ox-v2-testing"
    New-Item -ItemType Directory -Force $jars | Out-Null
    foreach($ver in '7.1.0_r7-robolectric-r1-i7','15-robolectric-12650502-i7'){
        $lib="android-all-instrumented-$ver.jar"
        if(!(Test-Path "$jars\$lib")){Copy-Item "$env:USERPROFILE\.m2\repository\org\robolectric\android-all-instrumented\$ver\$lib" $jars}
    }
    $moon=Join-Path $Tools "ox24-moon"
    New-Item -ItemType Directory -Force $moon | Out-Null
    Copy-Item moon.gradle "$moon\build.gradle" -Force
    Set-Content "$moon\settings.gradle" "rootProject.name='ox24-moon'"
    & "$Tools\gradle-8.9\bin\gradle.bat" -p $moon --offline --console=plain prepareOx
    Check-NativeResult 'Analyseur MoonGetter'
    Copy-Item "$moon\libs" "$tmp\app\libs" -Recurse
    Copy-Item settings.gradle,gradle.properties $tmp
    Copy-Item app\build.gradle,app\src "$tmp\app" -Recurse
    & "$Tools\gradle-8.9\bin\gradle.bat" -p $tmp "-PoxAndroidTestJars=$jars" --offline --console=plain :app:assembleRelease :app:testDebugUnitTest
    $result=$LASTEXITCODE
    if(Test-Path "$tmp\app\build\test-results\testDebugUnitTest"){
        New-Item -ItemType Directory -Force build\qa55 | Out-Null
        Copy-Item "$tmp\app\build\test-results\testDebugUnitTest\*.xml" build\qa55 -Force
    }
    if($result){throw "Tests ou compilation en échec dans $tmp"}
    Sign-OxPackage "$tmp\app\build\outputs\apk\release\app-release-unsigned.apk" 'Ox-Stream-V2' 'fr.oxstream.v2.cinema'
} finally {Pop-Location}
