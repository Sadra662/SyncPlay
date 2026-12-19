"""Bundle the standalone SyncPlay online room. Pass the output HTML path."""
from pathlib import Path
import sys

src = Path(__file__).resolve().parents[1] / "mobile"


def read(name):
    return (src / name).read_text(encoding="utf-8")


def inline(name):
    script = read(name).split("//# sourceMappingURL=")[0]
    if name == "peerjs.min.js":
        script = "/* PeerJS 1.5.5\n" + read("peerjs-LICENSE.txt") + " */\n" + script
    if "</script" in script.lower():
        raise ValueError(f"Unsafe inline script in {name}")
    return script


def build():
    page = read("online.html")
    page = page.replace('<link rel="stylesheet" href="style.css">',
                        "<style>" + read("style.css") + "</style>")
    page = page.replace('<script src="lang.js"></script>',
                        "<script>" + inline("lang.js") + "</script>")
    for script in ("peerjs.min.js", "phone-audio.js", "online.js"):
        page = page.replace(f'<script defer src="{script}"></script>', "")
    code = "\n;\n".join(inline(script) for script in ("peerjs.min.js", "phone-audio.js", "online.js"))
    return page.replace("</body>", "<script>" + code + "\n</script></body>")


if __name__ == "__main__":
    Path(sys.argv[1]).write_text(build(), encoding="utf-8", newline="\n")
