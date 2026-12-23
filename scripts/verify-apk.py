from pathlib import Path
from zipfile import ZipFile, ZIP_STORED
import json
import struct
import subprocess

root = Path(__file__).resolve().parents[1]
apk = root / 'dist/CocoaVision-0.6.0-debug.apk'
build_tools = Path('/home/ferdio/development/android-sdk/build-tools/35.0.0')
report = {'apk': str(apk.relative_to(root)), 'bytes': apk.stat().st_size}
classes = set()
with ZipFile(apk) as archive:
    assert archive.testzip() is None
    names = archive.namelist()
    assert len(names) == len(set(names))
    model = 'assets/models/best.onnx'
    assert archive.read(model) == (root / 'app/src/main/assets/models/best.onnx').read_bytes()
    assert archive.getinfo(model).compress_type == ZIP_STORED
    report['model_bytes'] = archive.getinfo(model).file_size
    report['model_matches_source'] = True
    import hashlib
    manifest_config = json.loads(archive.read('assets/models/manifest.json'))
    assert manifest_config['model']['sha256'] == hashlib.sha256(archive.read(model)).hexdigest()
    assert manifest_config['decode']['frame_stride'] == 1
    assert manifest_config['counting']['gps_fruit_assignment'] is False
    report['model_manifest_verified'] = True
    for asset, source in [
        ('logo', 'cocoavision_logo'),
        ('cocoa_photo', 'realistic_crisp_outdoor_photograph_of_ripe_and_unripe_cocoa_pods_growing'),
    ]:
        assert archive.read('assets/brand/' + asset + '.png') == (root / 'stitch_cocoavision_android_app' / source / 'screen.png').read_bytes()
    report['stitch_brand_assets_match'] = True
    report['native_abis'] = sorted({name.split('/')[1] for name in names if name.startswith('lib/') and name.endswith('/libonnxruntime.so')})
    assert 'arm64-v8a' in report['native_abis']
    report['dex_files'] = sorted(name for name in names if name.endswith('.dex'))
    for name in report['dex_files']:
        dex = archive.read(name)
        def u32(offset):
            return struct.unpack_from('<I', dex, offset)[0]
        string_count, string_offset = u32(56), u32(60)
        type_count, type_offset = u32(64), u32(68)
        class_count, class_offset = u32(96), u32(100)
        def get_string(index):
            offset = u32(string_offset + index * 4)
            while dex[offset] & 128:
                offset += 1
            offset += 1
            return dex[offset:dex.index(b'\0', offset)].decode('utf-8')
        for index in range(class_count):
            class_type = u32(class_offset + index * 32)
            descriptor = get_string(u32(type_offset + class_type * 4))
            assert descriptor not in classes, descriptor
            classes.add(descriptor)
    required = ['id/ac/cocoavision/MainActivity', 'id/ac/cocoavision/CocoaViewModel', 'id/ac/cocoavision/domain/Garden', 'id/ac/cocoavision/domain/GardenMap', 'id/ac/cocoavision/domain/FinalReport', 'id/ac/cocoavision/domain/GardenCsvKt', 'id/ac/cocoavision/domain/ProcessingQueueKt', 'id/ac/cocoavision/ui/ProcessingQueueScreenKt',
                'id/ac/cocoavision/domain/LetterboxTransform', 'id/ac/cocoavision/inference/OnnxFruitDetector',
                'id/ac/cocoavision/inference/VideoAnalyzer', 'id/ac/cocoavision/inference/SequentialVideoDecoder', 'id/ac/cocoavision/ui/GardenFlowKt', 'id/ac/cocoavision/ui/HarvestFlowKt', 'androidx/core/content/FileProvider',
                'androidx/camera/video/Recorder', 'ai/onnxruntime/OrtEnvironment']
    assert all('L' + name + ';' in classes for name in required)
    report['unique_dex_classes'] = len(classes)
    report['required_classes_present'] = required
    dex_content = b''.join(archive.read(name) for name in report['dex_files'])
    for label in ['Mulai Pemindaian', 'Simpan Data Kebun', 'Simpan Hasil Baris', 'Simpan Hasil Blok', 'Tinjau rekaman', 'Rencana panen', 'Riwayat versi lama']:
        assert label.encode() in dex_content, label
    report['new_prd_actions_present'] = True
    assert 'Lid/ac/cocoavision/domain/TrialHarvestParameters;' not in classes
    for label in ['Proses Semua Rekaman Lengkap', 'Antrean Pengolahan Semua Blok', 'Rekam Blok Lain', 'Produktivitas Q *', 'Jam kerja efektif T *', 'Target penyelesaian D *', 'Membaca frame pertama']:
        assert label.encode() in dex_content, label
    report['batch_recording_actions_present'] = True
    report['manual_parameter_fields_present_without_trial_defaults'] = True
badging = subprocess.check_output([build_tools / 'aapt', 'dump', 'badging', apk], text=True)
assert "name='id.ac.cocoavision'" in badging
assert "versionCode='6'" in badging and "versionName='0.6.0'" in badging
assert "launchable-activity: name='id.ac.cocoavision.MainActivity'" in badging
manifest = subprocess.check_output([build_tools / 'aapt', 'dump', 'xmltree', apk, 'AndroidManifest.xml'], text=True)
assert '${applicationId}' not in manifest
assert 'id.ac.cocoavision.videos' in manifest
report['application_id'] = 'id.ac.cocoavision'
report['version'] = '0.6.0'
assert 'android.permission.INTERNET' not in manifest
report['no_internet_permission'] = True
report['provider_authority_resolved'] = True
report['zip_crc_valid'] = True
subprocess.run([build_tools / 'apksigner', 'verify', '--verbose', apk], check=True)
subprocess.run([build_tools / 'zipalign', '-c', '-P', '16', '4', apk], check=True)
report['signature_and_alignment_valid'] = True
output = root / 'docs/verification/apk-structure-v6.json'
output.write_text(json.dumps(report, indent=2) + '\n')
print(json.dumps(report, indent=2))
