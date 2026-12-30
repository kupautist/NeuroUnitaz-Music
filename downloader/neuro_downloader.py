import concurrent.futures
import shutil
import subprocess
import sys
import threading
import tkinter as tk
from pathlib import Path

BASE_DIR = (
    Path(sys.executable).resolve().parent
    if getattr(sys, "frozen", False)
    else Path(__file__).resolve().parent
)
BUNDLE_DIR = Path(getattr(sys, "_MEIPASS", BASE_DIR))
DL_DIR = BASE_DIR / "downloads"
DL_DIR.mkdir(exist_ok=True)


def find_tool(name, extra=()):
    for d in (BUNDLE_DIR, BASE_DIR, *extra):
        p = Path(d) / name
        if p.exists():
            return str(p)
    return shutil.which(name) or ""


ADB_EXE = find_tool(
    "adb.exe",
    [r"C:\Users\kupautist\PycharmProjects\temporaryScripts\.music-tools\platform-tools"],
)
FFMPEG_EXE = find_tool("ffmpeg.exe")


def create_flags():
    return getattr(subprocess, "CREATE_NO_WINDOW", 0)


class App:
    def __init__(self, root):
        self.root = root
        root.title("Нейроунитаз Загрузчик")
        root.geometry("560x540")
        root.configure(bg="#0d1011")

        self.executor = concurrent.futures.ThreadPoolExecutor(max_workers=3)
        self.tasks = []
        self.task_seq = 0
        self.lock = threading.Lock()

        fg = "#fafafa"
        muted = "#a7adb0"
        card = "#1b1e20"
        accent = "#39e58c"

        tk.Label(root, text="Нейроунитаз Загрузчик", bg="#0d1011", fg=fg,
                 font=("Segoe UI", 15, "bold")).pack(anchor="w", padx=18, pady=(16, 4))
        tk.Label(root, text="YouTube / SoundCloud → MP3 → Телефон", bg="#0d1011", fg=muted,
                 font=("Segoe UI", 10)).pack(anchor="w", padx=18, pady=(0, 12))

        url_row = tk.Frame(root, bg="#0d1011")
        url_row.pack(fill="x", padx=18)

        self.url_var = tk.StringVar()
        self.entry = tk.Entry(url_row, textvariable=self.url_var, bg=card, fg=fg,
                              insertbackground=fg, relief="flat", font=("Segoe UI", 11))
        self.entry.pack(side="left", fill="x", expand=True, ipady=8)
        self.entry.focus_set()

        tk.Button(url_row, text="Вставить", command=self.paste_url, bg="#2a2f33", fg=fg,
                  relief="flat", font=("Segoe UI", 10), padx=10, pady=7,
                  cursor="hand2").pack(side="left", padx=(8, 0))

        self.entry.bind("<Control-KeyPress>", self._ctrl_hotkey)
        self.entry.bind("<Return>", lambda e: self.start_download())
        menu = tk.Menu(root, tearoff=0)
        menu.add_command(label="Вставить", command=lambda: self.entry.event_generate("<<Paste>>"))
        menu.add_command(label="Копировать", command=lambda: self.entry.event_generate("<<Copy>>"))
        menu.add_command(label="Вырезать", command=lambda: self.entry.event_generate("<<Cut>>"))
        self.entry.bind("<Button-3>", lambda e: menu.tk_popup(e.x_root, e.y_root))

        btn_row = tk.Frame(root, bg="#0d1011")
        btn_row.pack(fill="x", padx=18, pady=12)

        self.dl_btn = tk.Button(btn_row, text="Скачать MP3", command=self.start_download,
                                bg=fg, fg="#0d1011", relief="flat", font=("Segoe UI", 10, "bold"),
                                padx=14, pady=8, cursor="hand2")
        self.dl_btn.pack(side="left", padx=(0, 8))

        self.push_btn = tk.Button(btn_row, text="Отправить на телефон", command=self.start_push,
                                  bg=accent, fg="#0d1011", relief="flat", font=("Segoe UI", 10, "bold"),
                                  padx=14, pady=8, cursor="hand2")
        self.push_btn.pack(side="left")

        self.counts_var = tk.StringVar(value="Обрабатывается: 0  |  Готово: 0")
        tk.Label(root, textvariable=self.counts_var, bg="#0d1011", fg=accent,
                 font=("Segoe UI", 10, "bold")).pack(anchor="w", padx=18, pady=(0, 6))

        tk.Label(root, text="Обрабатывается / В очереди:", bg="#0d1011", fg=muted,
                 font=("Segoe UI", 9)).pack(anchor="w", padx=18)
        self.queue_box = tk.Listbox(root, bg=card, fg=fg, selectbackground="#2e3438",
                                    relief="flat", font=("Segoe UI", 9), height=5, activestyle="none")
        self.queue_box.pack(fill="x", padx=18, pady=(2, 10))

        tk.Label(root, text="Готово (MP3):", bg="#0d1011", fg=muted,
                 font=("Segoe UI", 9)).pack(anchor="w", padx=18)
        self.listbox = tk.Listbox(root, bg=card, fg=fg, selectbackground="#2e3438",
                                  relief="flat", font=("Segoe UI", 10), activestyle="none")
        self.listbox.pack(fill="both", expand=True, padx=18, pady=(2, 10))

        self.status_var = tk.StringVar(value="Вставь ссылку (Ctrl+V в любой раскладке) и нажми «Скачать MP3»")
        tk.Label(root, textvariable=self.status_var, bg="#0d1011", fg=muted,
                 font=("Segoe UI", 9), anchor="w", wraplength=520, justify="left").pack(
            fill="x", padx=18, pady=(0, 14)
        )
        self.refresh_ui()

    def _ctrl_hotkey(self, e):
        if e.keycode == 86:
            self.entry.event_generate("<<Paste>>")
            return "break"
        if e.keycode == 67:
            self.entry.event_generate("<<Copy>>")
            return "break"
        if e.keycode == 88:
            self.entry.event_generate("<<Cut>>")
            return "break"
        if e.keycode == 65:
            self.entry.select_range(0, tk.END)
            return "break"

    def paste_url(self):
        try:
            self.url_var.set(self.root.clipboard_get().strip())
        except tk.TclError:
            self.set_status("Буфер обмена пуст")

    def set_status(self, text):
        self.root.after(0, lambda: self.status_var.set(text))

    def refresh_ui(self):
        files = sorted(DL_DIR.glob("*.mp3"), key=lambda x: x.stat().st_mtime, reverse=True)
        self.listbox.delete(0, tk.END)
        for p in files:
            self.listbox.insert(tk.END, p.name)

        self.queue_box.delete(0, tk.END)
        with self.lock:
            active_tasks = [t for t in self.tasks if not t["done"]]
            for t in active_tasks:
                self.queue_box.insert(tk.END, f"{t['state']}  —  {t['label']}")
            active_count = len(active_tasks)

        self.counts_var.set(f"Обрабатывается: {active_count}  |  Готово: {len(files)}")

    def _schedule_refresh(self):
        self.root.after(0, self.refresh_ui)

    def start_download(self):
        raw = self.url_var.get().strip()
        if not raw:
            self.set_status("Вставь ссылку на YouTube или SoundCloud")
            return
        urls = [u.strip() for u in raw.splitlines() if u.strip()]
        self.url_var.set("")
        for url in urls:
            with self.lock:
                self.task_seq += 1
                task = {
                    "id": self.task_seq,
                    "url": url,
                    "label": url[:58] + ("..." if len(url) > 58 else ""),
                    "state": "⏳ В очереди",
                    "done": False,
                }
                self.tasks.append(task)
            self.executor.submit(self._download, task)
        self.refresh_ui()
        self.set_status(f"Добавлено в очередь: {len(urls)}. Можно вставлять следующую ссылку.")

    def _download(self, task):
        def update_task(state, label=None, done=False):
            with self.lock:
                task["state"] = state
                if label:
                    task["label"] = label
                task["done"] = done
            self._schedule_refresh()

        def on_progress(d):
            st = d.get("status")
            title = (d.get("info_dict") or {}).get("title")
            if st == "downloading":
                total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
                dl = d.get("downloaded_bytes") or 0
                pct = f"{int(dl * 100 / total)}%" if total else "..."
                update_task(f"⬇ {pct}", title)
            elif st == "finished":
                update_task("⚙ Конвертация MP3...", title)

        def on_post(d):
            if d.get("status") == "started":
                update_task("⚙ Обработка тегов...")

        update_task("⬇ Подключение...")
        try:
            import yt_dlp
            ydl_opts = {
                "format": "bestaudio/best",
                "outtmpl": str(DL_DIR / "%(artist,uploader)s - %(title)s.%(ext)s"),
                "postprocessors": [
                    {"key": "FFmpegExtractAudio", "preferredcodec": "mp3", "preferredquality": "0"},
                    {"key": "FFmpegMetadata"},
                    {"key": "EmbedThumbnail"},
                ],
                "writethumbnail": True,
                "ignoreerrors": True,
                "retries": 3,
                "fragment_retries": 3,
                "quiet": True,
                "no_warnings": True,
                "progress_hooks": [on_progress],
                "postprocessor_hooks": [on_post],
            }
            if FFMPEG_EXE:
                ydl_opts["ffmpeg_location"] = str(Path(FFMPEG_EXE).parent)
            with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                ydl.download([task["url"]])
            update_task("✅ Готово", done=True)
            self.set_status(f"Готово: {task['label']}")
        except Exception as e:
            update_task(f"❌ Ошибка: {str(e)[:40]}")
            self.set_status(f"Ошибка скачивания: {e}")

    def start_push(self):
        if not ADB_EXE:
            self.set_status("ADB не найден. Подключи телефон с отладкой по USB.")
            return
        files = sorted(DL_DIR.glob("*.mp3"))
        if not files:
            self.set_status("В папке downloads нет MP3 файлов")
            return
        self.push_btn.config(state="disabled")
        self.set_status(f"Отправка {len(files)} треков на телефон...")
        threading.Thread(target=self._push, args=(files,), daemon=True).start()

    def _push(self, files):
        try:
            res = subprocess.run([ADB_EXE, "devices"], capture_output=True, text=True,
                                 creationflags=create_flags())
            lines = [l for l in res.stdout.splitlines()[1:] if "\tdevice" in l]
            if not lines:
                self.set_status("Телефон не подключён или не авторизован по USB (отладка по USB)")
                return
            sent = 0
            for idx, f in enumerate(files, 1):
                self.set_status(f"Отправка ({idx}/{len(files)}): {f.name}")
                r = subprocess.run([ADB_EXE, "push", str(f), "/sdcard/Music/"],
                                   capture_output=True, text=True, creationflags=create_flags())
                if r.returncode == 0:
                    subprocess.run([
                        ADB_EXE, "shell", "content", "call",
                        "--uri", "content://media/external/file",
                        "--method", "scan_file",
                        "--arg", f"/storage/emulated/0/Music/{f.name}",
                    ], capture_output=True, text=True, creationflags=create_flags())
                    sent += 1
            subprocess.run([
                ADB_EXE, "shell", "content", "call",
                "--uri", "content://media/external/file",
                "--method", "scan_volume",
                "--arg", "external_primary",
            ], capture_output=True, text=True, creationflags=create_flags())
            self.set_status(f"Отправлено на телефон и проиндексировано: {sent}/{len(files)}")
        except Exception as e:
            self.set_status(f"Ошибка ADB: {e}")
        finally:
            self.root.after(0, lambda: self.push_btn.config(state="normal"))


if __name__ == "__main__":
    root = tk.Tk()
    App(root)
    root.mainloop()
