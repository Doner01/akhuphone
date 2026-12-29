# Builds the emoji sheet and ui/Emoji.java from the emoji-datasource-twitter npm package (Twemoji art, CC BY 4.0).
#   npm pack emoji-datasource-twitter && tar xzf emoji-datasource-twitter-*.tgz
#   python tools/emoji.py package/img/twitter/64
import os, sys
from PIL import Image

PAGES = [
    "1f600 1f603 1f604 1f601 1f606 1f605 1f923 1f602 1f642 1f643 1f60a 1f607 1f609 1f60d 1f970 1f618 1f60b 1f60e 1f913 "
    "1f914 1f610 1f60f 1f612 1f644 1f62c 1f62d 1f622 1f625 1f62e 1f631 1f620 1f621 1f92c 1f614 1f634 1f912 1f922 1f975 "
    "1f976 1f97a 1f633 1f973 1f974 1f608 1f921 1f47d 1f916 1f480",
    "1f44b 1f44c 1f44d 1f44e 1f44f 1f64c 1f91d 1f64f 1f446 1f447 1f448 1f449 1f4aa 1f91e 1f918 1f919 1f926 1f937 1f440 "
    "1f9e0 1f47b",
    "2764 1f9e1 1f49b 1f49a 1f499 1f49c 1f5a4 1f90d 1f494 1f495 1f496 1f497 1f498 2728 1f525 1f4a5 1f4af 2b50 1f31f 1f308 26a1 1f4a4",
    "1f436 1f431 1f42d 1f430 1f98a 1f43b 1f43c 1f427 1f438 1f984 1f41d 1f422 1f981 1f437 1f42e 1f414 1f419 1f420 1f42c "
    "1f40d 1f987 1f409 1f577 1f41b",
    "1f355 1f354 1f35f 1f32d 1f32e 1f363 1f35c 1f370 1f382 1f366 1f36a 1f369 1f36b 2615 1f964 1f353 1f34e 1f34c 1f349 1f955 1f35e 1f356",
    "1f389 1f381 1f388 1f3c6 1f3ae 1f3b2 1f3af 1f3b5 1f4f1 1f4bb 1f4f7 1f48e 1f5e1 26cf 1f6e1 1f3f9 1f4a3 1f680 1f3e0 1f319 "
    "2705 274c 2753 2757 26a0",
]
CELL, COLS = 48, 14

src = sys.argv[1]
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "client", "src", "main")
names, pages = [], []
for page in PAGES:
    row = []
    for cp in page.split():
        name = next(n for n in (cp, cp + "-fe0f") if os.path.exists(os.path.join(src, n + ".png")))
        if name not in names:
            names.append(name)
        row.append(names.index(name))
    pages.append(row)

rows = (len(names) + COLS - 1) // COLS
sheet = Image.new("RGBA", (COLS * CELL, rows * CELL))
for i, name in enumerate(names):
    art = Image.open(os.path.join(src, name + ".png")).convert("RGBA").resize((CELL, CELL), Image.LANCZOS)
    sheet.paste(art, (i % COLS * CELL, i // COLS * CELL))
sheet.save(os.path.join(root, "resources", "assets", "akhuphone", "emoji.png"), optimize=True)

java = """package uz.akhu.phone.mod.ui;

/** Made by tools/emoji.py. Do not edit. */
final class Emoji {
   static final int COLS = %d;
   static final int CELL = %d;
   static final String[] NAMES = {%s};
   static final int[][] PAGES = {%s};

   private Emoji() {
   }
}
""" % (COLS, CELL, ", ".join('"%s"' % n for n in names), ", ".join("{%s}" % ",".join(map(str, r)) for r in pages))
with open(os.path.join(root, "java", "uz", "akhu", "phone", "mod", "ui", "Emoji.java"), "w", encoding="utf-8") as f:
    f.write(java)
print(len(names), "emoji,", sheet.size)
