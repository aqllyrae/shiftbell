"""静态交叉校验：UI 调用的 vm.* / core.* 是否真实存在。"""
import re
import pathlib

root = pathlib.Path(r"C:\Users\kang\Documents\deepseek-harness\default-workspace\ShiftBell\app\src\main\java\com\lcs\shiftbell")


def members(path):
    src = path.read_text(encoding="utf-8")
    funcs = set(re.findall(r"\bfun\s+(\w+)\s*\(", src))
    props = set(re.findall(r"\b(?:va[lr])\s+(\w+)\b", src))
    vals = set(re.findall(r"\bval\s+(\w+)\s*[:=]", src))
    return funcs | props | vals


vm_members = members(root / "ui" / "MainViewModel.kt")
core_members = members(root / "core" / "ShiftBellCore.kt")
repo_members = members(root / "data" / "ShiftRepository.kt")
sound_members = members(root / "sound" / "SoundController.kt")
priv_members = members(root / "privilege" / "ShizukuBridge.kt")

def strip_imports(text):
    """去掉 import / package 行，避免把包路径误判成成员访问"""
    return "\n".join(
        line for line in text.splitlines()
        if not line.lstrip().startswith(("import ", "package ", "//", "*", "/*"))
    )


ui_files = list((root / "ui").glob("*.kt"))
problems = []

for f in ui_files:
    src = strip_imports(f.read_text(encoding="utf-8"))
    for name in sorted(set(re.findall(r"\bvm\.(\w+)", src))):
        if name not in vm_members:
            problems.append(f"{f.name}: vm.{name} 未在 MainViewModel 中定义")
    for name in sorted(set(re.findall(r"\bcore\.(\w+)", src))):
        if name not in core_members:
            problems.append(f"{f.name}: core.{name} 未在 ShiftBellCore 中定义")

# Core / ViewModel 内部对子系统的调用
sub_checks = [
    (root / "ui" / "MainViewModel.kt", r"core\.repository\.(\w+)", repo_members, "repository"),
    (root / "ui" / "MainViewModel.kt", r"core\.sound\.(\w+)", sound_members, "sound"),
    (root / "core" / "ShiftBellCore.kt", r"\bsound\.(\w+)", sound_members, "sound"),
    (root / "core" / "ShiftBellCore.kt", r"\bprivilege\.(\w+)", priv_members, "privilege"),
    (root / "sound" / "SoundController.kt", r"\bbridge\.(\w+)", priv_members, "bridge"),
    (root / "core" / "ShiftBellCore.kt", r"\brepository\.(\w+)", repo_members, "repository"),
]
for path, pattern, known, label in sub_checks:
    src = strip_imports(path.read_text(encoding="utf-8"))
    for name in sorted(set(re.findall(pattern, src))):
        if name not in known:
            problems.append(f"{path.name}: {label}.{name} 未定义")

print("=" * 60)
if problems:
    print(f"发现 {len(problems)} 处不匹配：")
    for p in problems:
        print("  -", p)
else:
    print("所有跨文件调用均能对应到真实成员")

print("=" * 60)
print(f"MainViewModel 成员数: {len(vm_members)}")
print(f"ShiftBellCore 成员数: {len(core_members)}")
print(f"ShiftRepository 成员数: {len(repo_members)}")
print(f"SoundController 成员数: {len(sound_members)}")
print(f"ShizukuBridge 成员数: {len(priv_members)}")
raise SystemExit(1 if problems else 0)
