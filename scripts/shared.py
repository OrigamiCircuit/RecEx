import subprocess, os, json, sys
from pathlib import Path

REPO_HOME = Path(os.getenv("GITHUB_WORKSPACE"))
VM_HOME = REPO_HOME.parent
RELEASES_HOME = VM_HOME / "releases"
LANGS_HOME = REPO_HOME / "langs"

def git(*args, **kwargs): return subprocess.run(["git", *args], **kwargs)
def gh(*args, **kwargs): return subprocess.run(["gh", *args], **kwargs)
def replace_region(path: Path, start, end, text):
    if not path.is_file():
        print("\n--- replace_region DEBUG ---")
        print("path:", path)
        print("path absolute:", path.is_absolute())
        print("path resolved:", path.resolve())
        print("path exists:", path.exists())
        print("path is_file:", path.is_file())
        print("path is_dir:", path.is_dir())
        print("path parent:", path.parent)
        print("parent exists:", path.parent.exists())
        print("parent is_file:", path.parent.is_file())
        print("parent is_dir:", path.parent.is_dir())
        print("parent resolved:", path.parent.resolve())
        print("working directory:", Path.cwd())
        print("GITHUB_WORKSPACE:", os.getenv("GITHUB_WORKSPACE"))
        print("REPO_HOME:", REPO_HOME)
        print("LANGS_HOME:", LANGS_HOME)
        print("----------------------------\n")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(f"{start}{text}{end}", encoding="utf-8")
        return
    with path.open("r+", encoding="utf-8") as file:
        content = file.read()
        if start not in content or end not in content: return
        start = content.index(start) + len(start)
        end = content.index(end)
        content = content[:start] + text + content[end:]
        file.seek(0)
        file.truncate()
        file.write(content)


