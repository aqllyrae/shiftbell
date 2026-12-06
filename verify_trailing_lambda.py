"""
检查 Kotlin 尾随 lambda 陷阱：
若自定义函数的最后一个参数不是函数类型，调用处写 `fn(a, b) { ... }` 会让
lambda 错绑到最后一个参数，编译失败（这正是 ShiftEditor.kt:157 的成因）。
"""
import re
import pathlib

root = pathlib.Path(
    r"C:\Users\kang\Documents\deepseek-harness\default-workspace\ShiftBell\app\src\main\java\com\lcs\shiftbell"
)

FUNC_TYPE = re.compile(r"->")


def split_top_level(s):
    """按顶层逗号切分参数，忽略括号/尖括号内部的逗号"""
    parts, depth, cur = [], 0, []
    for ch in s:
        if ch in "([<":
            depth += 1
        elif ch in ")]>":
            depth -= 1
        if ch == "," and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
    if "".join(cur).strip():
        parts.append("".join(cur))
    return [p.strip() for p in parts if p.strip()]


# 1. 收集所有函数定义
defs = {}      # name -> (file, last_param_is_func, params_desc)
kt_files = list(root.rglob("*.kt"))
for f in kt_files:
    src = f.read_text(encoding="utf-8")
    for m in re.finditer(r"\bfun\s+(\w+)\s*\((.*?)\)\s*(?::\s*[^\{=\n]+)?\s*\{", src, re.S):
        name, raw = m.group(1), m.group(2)
        params = split_top_level(raw)
        if not params:
            continue
        last = params[-1]
        is_func = bool(FUNC_TYPE.search(last))
        defs[name] = (f.name, is_func, last.strip())

problems = []

# 2. 检查调用处是否对非函数尾参用了尾随 lambda
for f in kt_files:
    src = f.read_text(encoding="utf-8")
    lines = src.splitlines()
    for m in re.finditer(r"\b(\w+)\s*\(", src):
        name = m.group(1)
        if name not in defs:
            continue
        # 排除函数定义本身：`fun foo(...) {` 的大括号是函数体，不是尾随 lambda
        prefix = src[:m.start()]
        if re.search(r"\bfun\s+$", prefix):
            continue
        _, is_func, last_desc = defs[name]
        if is_func:
            continue
        # 找到这个调用的右括号，再看后面是否紧跟 {
        start = m.end() - 1
        depth, i, n = 0, start, len(src)
        while i < n:
            if src[i] == "(":
                depth += 1
            elif src[i] == ")":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        after = src[i + 1: i + 40].lstrip()
        if after.startswith("{"):
            line_no = src[:m.start()].count("\n") + 1
            problems.append(
                f"{f.name}:{line_no}  {name}(...) 后用了尾随 lambda，"
                f"但其最后一个参数是 `{last_desc}`（非函数类型）"
            )

print("=" * 74)
print(f"检查 {len(kt_files)} 个文件，识别 {len(defs)} 个函数定义")
print("=" * 74)

if problems:
    print(f"发现 {len(problems)} 处尾随 lambda 绑定风险：")
    for p in problems:
        print("  -", p)
else:
    print("未发现尾随 lambda 参数错位问题")

print("=" * 74)
raise SystemExit(1 if problems else 0)
