from pathlib import Path
import os
import subprocess

ROOT = Path(__file__).resolve().parents[1]
CACHE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches/modules-2/files-2.1"
OUT = ROOT / "app/build/domain-verification"
OUT.mkdir(parents=True, exist_ok=True)


def jar(group, name, version):
    matches = [path for path in (CACHE / group / name / version).rglob("*.jar")
               if not path.name.endswith(("-sources.jar", "-javadoc.jar"))]
    if not matches:
        raise SystemExit(f"Dependensi belum tersedia di cache: {group}:{name}:{version}. Jalankan Gradle Sync terlebih dahulu.")
    return str(matches[0])


compiler = [jar("org.jetbrains.kotlin", name, "2.2.20") for name in [
    "kotlin-compiler-embeddable", "kotlin-stdlib", "kotlin-script-runtime", "kotlin-daemon-embeddable",
]] + [jar("org.jetbrains.kotlin", "kotlin-reflect", "1.6.10"),
      jar("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.8.0"),
      jar("org.jetbrains", "annotations", "13.0")]
classpath = os.pathsep.join([
    jar("org.jetbrains.kotlin", "kotlin-stdlib", "2.2.20"),
    jar("org.jetbrains.kotlinx", "kotlinx-serialization-core-jvm", "1.9.0"),
    jar("org.jetbrains.kotlinx", "kotlinx-serialization-json-jvm", "1.9.0"),
    jar("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.10.2"),
    jar("junit", "junit", "4.13.2"), jar("org.hamcrest", "hamcrest-core", "1.3"),
    jar("org.jetbrains", "annotations", "13.0"),
])
tests = sorted((ROOT / "app/src/test").rglob("*Test.kt"))
sources = sorted((ROOT / "app/src/main/java/id/ac/cocoavision/domain").glob("*.kt")) + [
    ROOT / "app/src/main/java/id/ac/cocoavision/data/CsvExport.kt",
    ROOT / "app/src/main/java/id/ac/cocoavision/data/GpsCsv.kt",
] + tests
test_jar = OUT / "tests.jar"
subprocess.run([
    "java", "-cp", os.pathsep.join(compiler), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
    "-no-stdlib", "-no-reflect", "-jvm-target", "17",
    "-Xplugin=" + jar("org.jetbrains.kotlin", "kotlin-serialization-compiler-plugin-embeddable", "2.2.20"),
    "-classpath", classpath, "-d", str(test_jar), *map(str, sources),
], check=True)
subprocess.run([
    "java", "-cp", str(test_jar) + os.pathsep + classpath, "org.junit.runner.JUnitCore",
    *["id.ac.cocoavision.domain." + path.stem for path in tests],
], check=True)
