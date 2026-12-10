# Runs Gradle with the JDK bundled in Android Studio.
#   .\build.ps1 assembleRelease     build the APK (app\build\outputs\apk\release)
#   .\build.ps1 test                run the unit tests
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'C:\Android'
New-Item -ItemType Directory -Force C:\Android\tmp | Out-Null
$env:TEMP = 'C:\Android\tmp'
$env:TMP = 'C:\Android\tmp'
# Works around Java failing with "Unable to establish loopback connection" on this PC. It is set here,
# not in gradle.properties, because that file is also used by the Linux build on GitHub.
$fix = '-Djdk.net.unixdomain.tmpdir=C:/Android/tmp'
$env:GRADLE_OPTS = $fix
& "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot "-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8 $fix" @args
exit $LASTEXITCODE
