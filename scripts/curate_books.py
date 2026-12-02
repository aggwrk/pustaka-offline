#!/usr/bin/env python3
"""
F15 Library Offline Data Curation & SQLite FTS5 Builder (Phase 1)

Extracts clean book summaries from the local F15 Library website dump (`d:\\baca`),
strips website junk (macOS `._*` AppleDouble files, CSS/JS bundles, analytics,
navigation, pagination pages), performs strict deduplication by `(title, author)`
and normalized content hash, converts `contentHtml` into clean structured Markdown,
extracts key takeaways, optionally compresses local cover images to WebP (<=300px),
and builds a compact, `VACUUM`-optimized SQLite database with FTS5 external-content
indexing.

Usage:
    python scripts/curate_books.py --input d:\\baca --output data\\books.db --gzip
"""

from __future__ import annotations

import argparse
import gzip
import hashlib
import html
import json
import os
import re
import shutil
import sqlite3
import time
from html.parser import HTMLParser
from pathlib import Path
from typing import Any

STREAM_RE = re.compile(
    r'window\.__reactRouterContext\.streamController\.enqueue\("([\s\S]*?)"\);\s*</script>'
)
WHITESPACE_RE = re.compile(r"\s+")
MULTI_NEWLINE_RE = re.compile(r"\n{3,}")
PALETTE_COUNT = 16


class CleanMarkdownParser(HTMLParser):
    """Converts book summary HTML into clean, readable Markdown."""

    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.parts: list[str] = []
        self.list_stack: list[tuple[str, int]] = []
        self.in_blockquote = False
        self.skip_depth = 0

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        tag = tag.lower()
        if tag in ("script", "style", "svg", "noscript"):
            self.skip_depth += 1
            return
        if self.skip_depth > 0:
            return

        if tag in ("h1", "h2"):
            self._ensure_blank_line()
            self.parts.append("## ")
        elif tag == "h3":
            self._ensure_blank_line()
            self.parts.append("### ")
        elif tag in ("h4", "h5", "h6"):
            self._ensure_blank_line()
            self.parts.append("#### ")
        elif tag == "p":
            self._ensure_blank_line()
        elif tag == "br":
            self.parts.append("\n")
        elif tag == "hr":
            self._ensure_blank_line()
            self.parts.append("---\n\n")
        elif tag == "blockquote":
            self._ensure_blank_line()
            self.in_blockquote = True
            self.parts.append("> ")
        elif tag == "ul":
            self._ensure_blank_line()
            self.list_stack.append(("ul", 0))
        elif tag == "ol":
            self._ensure_blank_line()
            self.list_stack.append(("ol", 0))
        elif tag == "li":
            if self.parts and not self.parts[-1].endswith("\n"):
                self.parts.append("\n")
            indent = "  " * max(0, len(self.list_stack) - 1)
            if self.list_stack and self.list_stack[-1][0] == "ol":
                kind, count = self.list_stack[-1]
                count += 1
                self.list_stack[-1] = (kind, count)
                self.parts.append(f"{indent}{count}. ")
            else:
                self.parts.append(f"{indent}- ")
        elif tag in ("strong", "b"):
            self.parts.append("**")
        elif tag in ("em", "i"):
            self.parts.append("*")

    def handle_endtag(self, tag: str) -> None:
        tag = tag.lower()
        if tag in ("script", "style", "svg", "noscript"):
            self.skip_depth = max(0, self.skip_depth - 1)
            return
        if self.skip_depth > 0:
            return

        if tag in ("h1", "h2", "h3", "h4", "h5", "h6", "p"):
            self._trim_trailing_spaces()
            self.parts.append("\n\n")
        elif tag == "blockquote":
            self.in_blockquote = False
            self._trim_trailing_spaces()
            self.parts.append("\n\n")
        elif tag in ("ul", "ol"):
            if self.list_stack:
                self.list_stack.pop()
            self._ensure_blank_line()
        elif tag == "li":
            self._trim_trailing_spaces()
            self.parts.append("\n")
        elif tag in ("strong", "b"):
            self.parts.append("**")
        elif tag in ("em", "i"):
            self.parts.append("*")

    def handle_data(self, data: str) -> None:
        if self.skip_depth > 0:
            return
        cleaned = data.replace("\u00a0", " ")
        cleaned = re.sub(r"[ \t\r\n]+", " ", cleaned)
        if not cleaned.strip():
            if self.parts and not self.parts[-1].endswith((" ", "\n", "**", "*")):
                self.parts.append(" ")
            return
        if self.parts and self.parts[-1].endswith(("\n", "## ", "### ", "#### ", "> ", "- ", ". ")):
            cleaned = cleaned.lstrip()
        self.parts.append(cleaned)

    def _ensure_blank_line(self) -> None:
        text = "".join(self.parts)
        if not text:
            return
        if text.endswith("\n\n"):
            return
        if text.endswith("\n"):
            self.parts.append("\n")
        else:
            self.parts.append("\n\n")

    def _trim_trailing_spaces(self) -> None:
        while self.parts and self.parts[-1].endswith(" "):
            self.parts[-1] = self.parts[-1].rstrip(" ")
            if not self.parts[-1]:
                self.parts.pop()
            else:
                break

    def get_markdown(self) -> str:
        raw = "".join(self.parts).replace("\u00a0", " ")
        # Clean empty bold/italic markers caused by whitespace-only tags
        raw = re.sub(r"\*\*\s*\*\*", "", raw)
        raw = re.sub(r"(?<!\*)\*\s*\*(?!\*)", "", raw)
        # Normalize spaces before newline
        lines = [line.rstrip() for line in raw.splitlines()]
        md = "\n".join(lines)
        md = MULTI_NEWLINE_RE.sub("\n\n", md).strip()
        return md


def decode_react_router_stream(html_text: str) -> dict[str, Any] | None:
    """Decodes React Router v7/Remix turbo-stream payload embedded in HTML."""
    match = STREAM_RE.search(html_text)
    if not match:
        return None
    escaped = match.group(1)
    json_str = json.loads(f'"{escaped}"')
    arr = json.loads(json_str)
    memo: dict[int, Any] = {}

    def resolve(idx: Any) -> Any:
        if not isinstance(idx, int):
            return idx
        if idx == -5:
            return None
        if idx in memo:
            return memo[idx]
        val = arr[idx]
        if val is None or not isinstance(val, (list, dict)):
            return val
        if isinstance(val, list):
            out_list: list[Any] = []
            memo[idx] = out_list
            for item in val:
                out_list.append(resolve(item) if isinstance(item, int) else item)
            return out_list
        out_dict: dict[str, Any] = {}
        memo[idx] = out_dict
        for k, v in val.items():
            key = arr[int(k[1:])] if k.startswith("_") and k[1:].isdigit() else k
            out_dict[key] = resolve(v) if isinstance(v, int) else v
        return out_dict

    return resolve(0)


def html_to_markdown(content_html: str) -> str:
    parser = CleanMarkdownParser()
    parser.feed(content_html)
    parser.close()
    return parser.get_markdown()


def extract_key_takeaways(markdown: str, subtitle: str) -> str:
    """
    Extracts structured key takeaways from Markdown headings or explicit takeaway
    sections, falling back to concise bullet points of the book's core sections.
    """
    bullets: list[str] = []
    # Check for explicit 'Intisarinya' / 'Poin Utama' section bullets first
    takeaway_match = re.search(
        r"(?:\*\*|##\s*)(?:Intisarinya|Poin\s*(?:Utama|Penting|Kunci)|Key\s*Takeaways).*?\n([\s\S]{0,1600})",
        markdown,
        flags=re.IGNORECASE,
    )
    if takeaway_match:
        block = takeaway_match.group(1)
        for line in block.splitlines():
            stripped = line.strip()
            if stripped.startswith("## "):
                break
            if re.match(r"^(?:[-*]|\d+\.)\s+", stripped) or re.match(r"^\*\*\d+\.", stripped):
                clean_line = re.sub(r"^(?:[-*]|\d+\.)\s+", "", stripped)
                clean_line = clean_line.replace("**", "").strip()
                if len(clean_line) > 10:
                    bullets.append(clean_line)
            if len(bullets) >= 6:
                break

    # Otherwise derive takeaways from main section headings (excluding hook & 'Tentang Buku Asli')
    if not bullets:
        headings = re.findall(r"^##\s+(.+)$", markdown, flags=re.MULTILINE)
        for h in headings:
            clean_h = h.replace("**", "").replace("*", "").strip()
            lower_h = clean_h.lower()
            if not clean_h or lower_h == subtitle.lower():
                continue
            if lower_h.startswith("tentang buku asli"):
                continue
            bullets.append(clean_h)
            if len(bullets) >= 7:
                break

    return "\n".join(bullets)


def optimize_local_covers(covers_dir: Path, out_dir: Path, max_width: int = 300) -> int:
    """
    Optional WebP cover compression if local cover images are provided.
    In the F15 Library offline dump, covers are external URLs and local image
    assets are website splash/cert badges, so this is skipped unless --covers-dir is passed.
    """
    try:
        from PIL import Image  # type: ignore
    except ImportError:
        return 0

    if not covers_dir.exists():
        return 0
    out_dir.mkdir(parents=True, exist_ok=True)
    count = 0
    for img_path in covers_dir.iterdir():
        if img_path.name.startswith("._") or img_path.suffix.lower() not in (
            ".jpg",
            ".jpeg",
            ".png",
            ".webp",
            ".avif",
        ):
            continue
        with Image.open(img_path) as im:
            im = im.convert("RGB")
            if im.width > max_width:
                ratio = max_width / float(im.width)
                im = im.resize((max_width, int(im.height * ratio)), Image.Resampling.LANCZOS)
            target = out_dir / f"{img_path.stem}.webp"
            im.save(target, "WEBP", quality=75, method=6)
            count += 1
    return count


def compute_palette_index(slug: str) -> int:
    digest = hashlib.md5(slug.encode("utf-8")).digest()
    return digest[0] % PALETTE_COUNT


def curate_and_build_db(
    input_dir: Path,
    output_db: Path,
    covers_dir: Path | None = None,
    create_gzip: bool = True,
) -> dict[str, Any]:
    t0 = time.perf_counter()
    books_dir = input_dir / "books"
    if not books_dir.is_dir():
        raise FileNotFoundError(f"Books directory not found: {books_dir}")

    if covers_dir:
        optimize_local_covers(covers_dir, output_db.parent / "covers_webp")

    html_files = sorted(
        p for p in books_dir.iterdir()
        if p.is_file() and not p.name.startswith("._") and p.suffix.lower() == ".html"
    )

    seen_ids: set[int] = set()
    seen_title_author: set[tuple[str, str]] = set()
    seen_content_hashes: set[str] = set()
    collections_map: dict[int, tuple[int, str, str, int]] = {}
    book_rows: list[tuple[Any, ...]] = []
    book_collection_rows: list[tuple[int, int]] = []
    duplicates_removed = 0
    invalid_files = 0

    for html_path in html_files:
        raw_html = html_path.read_text(encoding="utf-8", errors="replace")
        root = decode_react_router_stream(raw_html)
        if not root:
            invalid_files += 1
            continue
        loader_data = root.get("loaderData") or {}
        shell_data = loader_data.get("routes/shell") or {}
        for col in shell_data.get("collections") or []:
            cid = int(col["id"])
            if cid not in collections_map:
                collections_map[cid] = (
                    cid,
                    str(col["slug"]),
                    html.unescape(str(col["name"])).strip(),
                    int(col.get("bookCount") or 0),
                )

        book = (loader_data.get("routes/book") or {}).get("book")
        if not book:
            invalid_files += 1
            continue

        book_id = int(book["id"])
        slug = str(book["slug"]).strip()
        title = html.unescape(str(book["title"])).strip()
        author = html.unescape(str(book.get("author") or "Anonim")).strip()
        subtitle = html.unescape(str(book.get("summary") or "")).strip()
        read_minutes = int(book.get("readMinutes") or 10)
        word_count = int(book.get("wordCount") or 0)
        published_at = str(book.get("publishedAt") or "")
        content_html = str(book.get("contentHtml") or "")

        content_md = html_to_markdown(content_html)
        norm_title_author = (
            WHITESPACE_RE.sub(" ", title.lower()),
            WHITESPACE_RE.sub(" ", author.lower()),
        )
        content_hash = hashlib.sha256(
            WHITESPACE_RE.sub(" ", content_md.lower()).encode("utf-8")
        ).hexdigest()

        if (
            book_id in seen_ids
            or norm_title_author in seen_title_author
            or content_hash in seen_content_hashes
        ):
            duplicates_removed += 1
            continue

        seen_ids.add(book_id)
        seen_title_author.add(norm_title_author)
        seen_content_hashes.add(content_hash)

        cols = book.get("collections") or []
        col_names: list[str] = []
        for col in cols:
            cid = int(col["id"])
            cname = html.unescape(str(col["name"])).strip()
            cslug = str(col["slug"]).strip()
            if cid not in collections_map:
                collections_map[cid] = (cid, cslug, cname, 0)
            col_names.append(cname)
            book_collection_rows.append((book_id, cid))

        primary_collection = col_names[0] if col_names else "Umum"
        categories = ", ".join(col_names) if col_names else "Umum"
        key_takeaways = extract_key_takeaways(content_md, subtitle)
        palette = compute_palette_index(slug)

        book_rows.append(
            (
                book_id,
                slug,
                title,
                author,
                subtitle,
                primary_collection,
                categories,
                read_minutes,
                word_count,
                published_at,
                key_takeaways,
                content_md,
                palette,
            )
        )

    output_db.parent.mkdir(parents=True, exist_ok=True)
    if output_db.exists():
        output_db.unlink()

    conn = sqlite3.connect(str(output_db))
    try:
        conn.execute("PRAGMA page_size = 4096")
        conn.execute("PRAGMA journal_mode = DELETE")
        conn.execute("PRAGMA synchronous = OFF")
        conn.execute("PRAGMA temp_store = MEMORY")
        conn.execute("PRAGMA foreign_keys = ON")

        conn.executescript(
            """
            CREATE TABLE collections (
                id INTEGER PRIMARY KEY NOT NULL,
                slug TEXT NOT NULL,
                name TEXT NOT NULL,
                book_count INTEGER NOT NULL
            );

            CREATE UNIQUE INDEX idx_collections_slug ON collections(slug);
            CREATE INDEX idx_collections_name ON collections(name);

            CREATE TABLE books (
                id INTEGER PRIMARY KEY NOT NULL,
                slug TEXT NOT NULL,
                title TEXT NOT NULL,
                author TEXT NOT NULL,
                subtitle TEXT NOT NULL,
                primary_collection TEXT NOT NULL,
                categories TEXT NOT NULL,
                read_minutes INTEGER NOT NULL,
                word_count INTEGER NOT NULL,
                published_at TEXT NOT NULL,
                key_takeaways TEXT NOT NULL,
                content_md TEXT NOT NULL,
                cover_palette INTEGER NOT NULL
            );

            CREATE UNIQUE INDEX idx_books_slug ON books(slug);
            CREATE INDEX idx_books_title ON books(title);
            CREATE INDEX idx_books_author ON books(author);
            CREATE INDEX idx_books_collection ON books(primary_collection);

            CREATE TABLE book_collections (
                book_id INTEGER NOT NULL,
                collection_id INTEGER NOT NULL,
                PRIMARY KEY (book_id, collection_id),
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
                FOREIGN KEY (collection_id) REFERENCES collections(id) ON DELETE CASCADE
            );

            CREATE INDEX idx_book_collections_collection_id
                ON book_collections(collection_id);

            CREATE TABLE user_book_state (
                book_id INTEGER PRIMARY KEY NOT NULL,
                is_bookmarked INTEGER NOT NULL DEFAULT 0,
                is_read INTEGER NOT NULL DEFAULT 0,
                last_read_at INTEGER NOT NULL DEFAULT 0,
                scroll_progress REAL NOT NULL DEFAULT 0.0,
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            );

            CREATE INDEX idx_user_state_bookmarked ON user_book_state(is_bookmarked);
            CREATE INDEX idx_user_state_read ON user_book_state(is_read);
            CREATE INDEX idx_user_state_last_read ON user_book_state(last_read_at);

            CREATE VIRTUAL TABLE books_fts USING fts5(
                title,
                author,
                categories,
                subtitle,
                key_takeaways,
                content_md,
                content='books',
                content_rowid='id',
                tokenize='unicode61 remove_diacritics 2'
            );
            """
        )

        # Recompute accurate collection book counts from curated dataset
        actual_counts: dict[int, int] = {}
        for _, cid in book_collection_rows:
            actual_counts[cid] = actual_counts.get(cid, 0) + 1
        final_collections = [
            (cid, slug, name, actual_counts.get(cid, 0))
            for cid, slug, name, _ in sorted(collections_map.values(), key=lambda x: x[2])
        ]

        conn.executemany(
            "INSERT INTO collections(id, slug, name, book_count) VALUES (?, ?, ?, ?)",
            final_collections,
        )
        conn.executemany(
            """
            INSERT INTO books(
                id, slug, title, author, subtitle, primary_collection, categories,
                read_minutes, word_count, published_at, key_takeaways, content_md,
                cover_palette
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            book_rows,
        )
        conn.executemany(
            "INSERT INTO book_collections(book_id, collection_id) VALUES (?, ?)",
            book_collection_rows,
        )

        conn.execute("INSERT INTO books_fts(books_fts) VALUES('rebuild')")
        conn.execute("INSERT INTO books_fts(books_fts) VALUES('optimize')")
        conn.commit()
        conn.execute("PRAGMA optimize")
        conn.execute("VACUUM")
    finally:
        conn.close()

    gz_path: Path | None = None
    if create_gzip:
        gz_path = Path(f"{output_db}.gz")
        with output_db.open("rb") as src, gzip.open(gz_path, "wb", compresslevel=9) as dst:
            shutil.copyfileobj(src, dst, length=1024 * 1024)

    elapsed = time.perf_counter() - t0
    return {
        "scanned_files": len(html_files),
        "curated_books": len(book_rows),
        "collections": len(collections_map),
        "duplicates_removed": duplicates_removed,
        "invalid_files": invalid_files,
        "db_size_mb": round(output_db.stat().st_size / (1024 * 1024), 2),
        "gz_size_mb": round(gz_path.stat().st_size / (1024 * 1024), 2) if gz_path else None,
        "elapsed_sec": round(elapsed, 2),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Curate F15 Library dump into SQLite + FTS5.")
    parser.add_argument("--input", type=Path, default=Path(r"d:\baca"))
    parser.add_argument("--output", type=Path, default=Path(r"d:\buku\data\books.db"))
    parser.add_argument("--covers-dir", type=Path, default=None)
    parser.add_argument("--no-gzip", action="store_true")
    args = parser.parse_args()

    stats = curate_and_build_db(
        input_dir=args.input,
        output_db=args.output,
        covers_dir=args.covers_dir,
        create_gzip=not args.no_gzip,
    )
    print(json.dumps(stats, indent=2))


if __name__ == "__main__":
    main()
