Set-Location $PSScriptRoot
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$jar="android-35/android.jar"
./android-15/aapt2.exe compile --dir res -o res.zip
./android-15/aapt2.exe link --java out -I $jar --manifest AndroidManifest.xml -A assets -o base.apk res.zip
javac --release 8 -cp $jar -d out Main.java Player.java NowPlaying.java Widget.java Output.java out/app/neurounitaz/demo/R.java
jar cf code.jar -C out app
java -cp android-15/lib/d8.jar com.android.tools.r8.D8 --lib $jar --min-api 26 --output out code.jar
jar uf base.apk -C out classes.dex
./android-15/zipalign.exe -f 4 base.apk aligned.apk
java -jar android-15/lib/apksigner.jar sign --ks demo.p12 --ks-pass pass:android --out NeuroMusic.apk aligned.apk
java -jar android-15/lib/apksigner.jar verify --verbose NeuroMusic.apk
