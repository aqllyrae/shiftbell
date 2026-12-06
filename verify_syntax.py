"""语法卫生检查：Kotlin 括号/字符串平衡、XML 合法性、资源引用完整性。"""
import pathlib
import re
import xml.etree.ElementTree as ET

root = pathlib.Path(r"C:\Users\kang\Documents\deepseek-harness\default-workspace\ShiftBell")
src_root = root / "app" / "src" / "main"

problems = []


def scan_kotlin(path):
    """逐字符扫描，跳过注释与字符串，检查括号配对和字符串闭合"""
    text = path.read_text(encoding="utf-8")
    stack = []
    pairs = {")": "(", "]": "[", "}": "{"}
    i, n = 0, len(text)
    line = 1
    in_line_comment = False
    in_block_comment = False
    in_string = False
    raw_string = False

    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""

        if c == "\n":
            line += 1
            in_line_comment = False
            i += 1
            continue

        if in_line_comment:
            i += 1
            continue

        if in_block_comment:
            if c == "*" and nxt == "/":
                in_block_comment = False
                i += 2
                continue
            i += 1
            continue

        if in_string:
            if raw_string:
                if text.startswith('"""', i):
                    in_string = False
                    raw_string = False
                    i += 3
                    continue
                i += 1
                continue
            if c == "\\":
                i += 2
                continue
            if c == '"':
                in_string = False
            i += 1
            continue

        if c == "/" and nxt == "/":
            in_line_comment = True
            i += 2
            continue
        if c == "/" and nxt == "*":
            in_block_comment = True
            i += 2
            continue
        if text.startswith('"""', i):
            in_string = True
            raw_string = True
            i += 3
            continue
        if c == '"':
            in_string = True
            i += 1
            continue

        if c in "([{":
            stack.append((c, line))
        elif c in ")]}":
            if not stack:
                problems.append(f"{path.name}:{line} 多余的 '{c}'")
            else:
                opener, oline = stack.pop()
                if opener != pairs[c]:
                    problems.append(f"{path.name}:{line} '{c}' 与第 {oline} 行的 '{opener}' 不匹配")
        i += 1

    if in_string:
        problems.append(f"{path.name}: 存在未闭合的字符串")
    for opener, oline in stack:
        problems.append(f"{path.name}: 第 {oline} 行的 '{opener}' 未闭合")


kt_files = sorted(src_root.rglob("*.kt"))
for f in kt_files:
    scan_kotlin(f)

xml_files = sorted(src_root.rglob("*.xml"))
for f in xml_files:
    try:
        ET.parse(f)
    except ET.ParseError as e:
        problems.append(f"{f.name}: XML 解析失败 {e}")

print("=" * 64)
print(f"检查了 {len(kt_files)} 个 Kotlin 文件、{len(xml_files)} 个 XML 文件")
print("=" * 64)

# 资源引用一致性
strings_refs = set()
for f in kt_files:
    src = f.read_text(encoding="utf-8")
    strings_refs |= set(re.findall(r"R\.string\.(\w+)", src))

declared = set()
strings_xml = src_root / "res" / "values" / "strings.xml"
for elem in ET.parse(strings_xml).getroot():
    if elem.tag == "string":
        declared.add(elem.get("name"))

missing = strings_refs - declared
if missing:
    problems.append(f"代码引用了未声明的字符串: {sorted(missing)}")

drawable_refs = set()
for f in kt_files:
    src = f.read_text(encoding="utf-8")
    drawable_refs |= set(re.findall(r"R\.drawable\.(\w+)", src))
for name in sorted(drawable_refs):
    if not (src_root / "res" / "drawable" / f"{name}.xml").exists() and \
       not (src_root / "res" / "drawable" / f"{name}.png").exists():
        problems.append(f"缺少 drawable: {name}")

if problems:
    print(f"发现 {len(problems)} 个问题：")
    for p in problems:
        print("  -", p)
else:
    print("括号配对、字符串闭合、XML 合法性、资源引用全部通过")

print("=" * 64)
print(f"字符串声明 {len(declared)} 个，代码引用 {len(strings_refs)} 个，drawable 引用 {len(drawable_refs)} 个")
raise SystemExit(1 if problems else 0)
