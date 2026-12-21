"""Build the standalone Android app using JDK 17+ and Android SDK 36. No network access."""
from pathlib import Path
import os, sys, shutil, subprocess as sp, zipfile, hashlib, secrets, tempfile, re

ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
SDK = Path(os.environ.get("ANDROID_SDK_ROOT") or os.environ["ANDROID_HOME"]).resolve()
JDK = Path(os.environ["JAVA_HOME"]).resolve()
BIN = SDK / "build-tools" / "36.0.0"
ANDROID = SDK / "platforms" / "android-36" / "android.jar"
SRC = ROOT / "app" / "src" / "main"
APP = "io.github.jirkasprog.mydecimalclock"
VERSION = "1.1.0"
VERSION_CODE = 2
OUT = ROOT / "build"
OUT.mkdir(exist_ok=True)
WORK = Path(tempfile.mkdtemp(dir=OUT, prefix="apk-"))
EXT = ".exe" if os.name == 'nt' else ''
JAVA = JDK / "bin" / ("java"+EXT)
JAVAC = JDK / "bin" / ("javac"+EXT)
AAPT = BIN / ("aapt2"+EXT)
ALIGN = BIN / ("zipalign"+EXT)
SIGN = [JAVA, "-jar", BIN / "lib" / "apksigner.jar"]

def run(*cmd):
    sp.run([str(x) for x in cmd], check=True)

def build():
    tests = WORK / 'tests'
    tests.mkdir()
    run(JAVAC,'-encoding','UTF-8','--release','8','-d',tests,SRC/'java'/APP.replace('.','/')/'DecimalTime.java',ROOT/'tests/DecimalTimeTest.java')
    run(JAVA,'-cp',tests,APP+'.DecimalTimeTest')
    res = WORK / "res.zip"
    gen, classes, dex = (WORK / i for i in ("gen", "classes", "dex"))
    for d in (gen, classes, dex): d.mkdir()
    m = (SRC / "AndroidManifest.xml").read_text(encoding="utf-8-sig")
    m = m.replace("<manifest ", '<manifest package="'+APP+'" ',1)
    (WORK / "AndroidManifest.xml").write_text(m, encoding='utf-8')
    run(AAPT,'compile','--dir',SRC/'res','-o',res)
    apk = WORK / "base.apk"
    run(AAPT,'link','-o',apk,'-I',ANDROID,'--manifest',WORK/'AndroidManifest.xml',
        '--java',gen,'--min-sdk-version','23','--target-sdk-version','36','--version-code',str(VERSION_CODE),
        '--version-name',VERSION,'--no-auto-version',res)
    run(JAVAC,'-encoding','UTF-8','-source','8','-target','8','-Xlint:-options','-g:none',
        '-bootclasspath',str(ANDROID)+os.pathsep+str(BIN/'core-lambda-stubs.jar'),'-d',classes,
        *sorted((SRC/'java').rglob('*.java')),*sorted(gen.rglob('*.java')))
    jar = WORK/'classes.jar'
    run(JDK/'bin'/('jar'+EXT),'cf',jar,'-C',classes,'.')
    run(JAVA,'-cp',BIN/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','23',
        '--lib',ANDROID,'--output',dex,jar)
    with zipfile.ZipFile(apk,'a',zipfile.ZIP_DEFLATED) as z:
        for p in dex.glob('*.dex'):z.write(p,p.name)
        assert not any(n.startswith("lib/") for n in z.namelist())
    aligned = WORK/'aligned.apk'
    run(ALIGN,'-f','-P','16','4',apk,aligned)
    # The release key never enters the APK, source archive or command line.
    folder=ROOT/'.signing'
    folder.mkdir(mode=0o700,exist_ok=True)
    file=folder/'mydecimalclock.p12'
    pwd=folder/'password'
    if not file.exists() and not pwd.exists():
        with pwd.open('x') as out:out.write(secrets.token_urlsafe(34))
        if os.name!='nt':pwd.chmod(0o600)
        os.environ['MDC_SIGN_PASS']=pwd.read_text().strip()
        run(JDK/'bin'/('keytool'+EXT),'-genkeypair','-keystore',file,'-alias','mydecimalclock','-storetype','PKCS12',
            '-storepass:env','MDC_SIGN_PASS','-dname','CN=My Decimal Clock, O=Jirkas-prog','-keyalg','RSA',
            '-keysize','3072','-validity','12000','-noprompt')
    if not file.exists() or not pwd.exists():raise RuntimeError('Restore both files of the existing signing identity.')
    os.environ['MDC_SIGN_PASS']=pwd.read_text().strip()
    signed=WORK/'signed.apk'
    run(*SIGN,'sign','--ks',file,'--ks-key-alias','mydecimalclock','--ks-pass','env:MDC_SIGN_PASS',
        '--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','true',
        '--v4-signing-enabled','false','--out',signed,aligned)
    del os.environ['MDC_SIGN_PASS']
    run(*SIGN,'verify','--verbose','--print-certs','--min-sdk-version','23',signed)
    run(ALIGN,'-c','-P','16','4',signed)
    badging=sp.check_output([str(AAPT),'dump','badging',str(signed)]).decode('utf-8','replace')
    assert re.search(r"(?m)^(?:minSdkVersion|sdkVersion):'23'", badging)
    assert all(s in badging for s in [f"package: name='{APP}' versionCode='{VERSION_CODE}' versionName='{VERSION}'", "provides-component:'app-widget'","targetSdkVersion:'36'","application-label:'My Decimal Clock'"])
    assert 'native-code:' not in badging and 'application-debuggable' not in badging
    target=ROOT/('My-Decimal-Clock-'+VERSION+'-universal.apk')
    shutil.copyfile(signed,target)
    sha=hashlib.sha256(target.read_bytes()).hexdigest()
    (ROOT/'SHA256SUMS.txt').write_text(sha+'  '+target.name+'\n',encoding='ascii')
    print(target.name,target.stat().st_size,sha,flush=True)

if __name__=="__main__":build()
