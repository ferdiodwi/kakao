from pathlib import Path
import argparse
import os
import subprocess

parser = argparse.ArgumentParser(description="Uji inferensi model ONNX pada CPU komputer menggunakan runtime JVM.")
parser.add_argument("--runtime-jar", required=True, type=Path, help="onnxruntime-1.24.3.jar untuk JVM desktop, bukan AAR Android")
args = parser.parse_args()
ROOT = Path(__file__).resolve().parents[1]
CACHE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches/modules-2/files-2.1"
OUT = ROOT / "app/build/domain-verification"


def jar(group, name, version):
    matches = [path for path in (CACHE / group / name / version).rglob("*.jar")
               if not path.name.endswith(("-sources.jar", "-javadoc.jar"))]
    if not matches:
        raise SystemExit(f"Dependensi belum tersedia: {group}:{name}:{version}")
    return str(matches[0])


if not args.runtime_jar.is_file() or not (OUT / "tests.jar").is_file():
    raise SystemExit("Sediakan JAR runtime dan jalankan scripts/verify-domain.py terlebih dahulu.")
compiler = [jar("org.jetbrains.kotlin", name, "2.2.20") for name in [
    "kotlin-compiler-embeddable", "kotlin-stdlib", "kotlin-script-runtime", "kotlin-daemon-embeddable",
]] + [jar("org.jetbrains.kotlin", "kotlin-reflect", "1.6.10"),
      jar("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.8.0"), jar("org.jetbrains", "annotations", "13.0")]
classpath = os.pathsep.join([str(args.runtime_jar.resolve()), str(OUT / "tests.jar"),
    jar("org.jetbrains.kotlin", "kotlin-stdlib", "2.2.20"),
    jar("org.jetbrains.kotlinx", "kotlinx-serialization-core-jvm", "1.9.0")])
subprocess.run(["java", "-cp", os.pathsep.join(compiler), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
    "-no-stdlib", "-no-reflect", "-jvm-target", "17", "-classpath", classpath,
    "-d", str(OUT / "model-smoke.jar"), str(ROOT / "scripts/ModelSmoke.kt")], check=True)
model = ROOT / "app/src/main/assets/models/best.onnx"
subprocess.run(["java", "-cp", str(OUT / "model-smoke.jar") + os.pathsep + classpath,
                "ModelSmokeKt", str(model)], check=True)
