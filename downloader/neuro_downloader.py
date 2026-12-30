import concurrent.futures
import logging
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
LOG_FILE = BASE_DIR / "downloader.log"

logging.basicConfig(
    filename=str(LOG_FILE),
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
    encoding="utf-8",
)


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


class TaskLogger:
    def __init__(self, task, on_update):
        self.task = task
        self.on_update = on_update

    def debug(self, msg):
        pass

    def warning(self, msg):
        logging.warning("[%s] %s", self.task["url"], msg)

    def error(self, msg):
        logging.error("[%s] %s", self.task["url"], msg)
        self.task["skipped"].append(str(msg))
        self.task["has_issues"] = True
        self.on_update()


class App:
    def __init__(self, root):
        self.root = root
        root.title("Нейроунитаз Загрузчик")
        root.geometry("680x620")
        root.configure(bg="#0d1011")

        self.executor = concurrent.futures.ThreadPoolExecutor(max_workers=3)
        self.tasks = []
        self.visible_tasks = []
        self.task_seq = 0
        self.lock = threading.Lock()
        self.pause_event = threading.Event()
        self.pause_event.set()
        self.paused = False
        self.push_progress = ""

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
                                padx=11, pady=8, cursor="hand2")
        self.dl_btn.pack(side="left", padx=(0, 6))

        self.push_btn = tk.Button(btn_row, text="Отправить на телефон", command=self.start_push,
                                  bg=accent, fg="#0d1011", relief="flat", font=("Segoe UI", 10, "bold"),
                                  padx=11, pady=8, cursor="hand2")
        self.push_btn.pack(side="left", padx=(0, 6))

        self.pause_btn = tk.Button(btn_row, text="Пауза", command=self.toggle_pause,
                                   bg="#2a2f33", fg=fg, relief="flat", font=("Segoe UI", 10),
                                   padx=11, pady=8, cursor="hand2")
        self.pause_btn.pack(side="left", padx=(0, 6))

        self.retry_btn = tk.Button(btn_row, text="Повторить ошибки", command=self.retry_failed,
                                   bg="#2a2f33", fg=fg, relief="flat", font=("Segoe UI", 10),
                                   padx=11, pady=8, cursor="hand2")
        self.retry_btn.pack(side="left", padx=(0, 6))

        self.clean_btn = tk.Button(btn_row, text="Очистить на ПК", command=self.start_cleanup,
                                   bg="#2a2f33", fg=fg, relief="flat", font=("Segoe UI", 10),
                                   padx=11, pady=8, cursor="hand2")
        self.clean_btn.pack(side="left")

        self.counts_var = tk.StringVar(value="Обрабатывается: 0  |  Готово: 0")
        tk.Label(root, textvariable=self.counts_var, bg="#0d1011", fg=accent,
                 font=("Segoe UI", 10, "bold")).pack(anchor="w", padx=18, pady=(0, 6))

        q_head = tk.Frame(root, bg="#0d1011")
        q_head.pack(fill="x", padx=18)
        tk.Label(q_head, text="Очередь и отчёт (двойной клик — полная ссылка / ошибки):",
                 bg="#0d1011", fg=muted, font=("Segoe UI", 9)).pack(side="left")

        q_frame = tk.Frame(root, bg="#0d1011")
        q_frame.pack(fill="x", padx=18, pady=(2, 10))
        q_xscroll = tk.Scrollbar(q_frame, orient="horizontal")
        self.queue_box = tk.Listbox(q_frame, bg=card, fg=fg, selectbackground="#2e3438",
                                    relief="flat", font=("Segoe UI", 9), height=6,
                                    activestyle="none", xscrollcommand=q_xscroll.set)
        q_xscroll.config(command=self.queue_box.xview)
        self.queue_box.pack(fill="x")
        q_xscroll.pack(fill="x")
        self.queue_box.bind("<Double-Button-1>", self.open_task_details)

        tk.Label(root, text="Готово (MP3):", bg="#0d1011", fg=muted,
                 font=("Segoe UI", 9)).pack(anchor="w", padx=18)
        self.listbox = tk.Listbox(root, bg=card, fg=fg, selectbackground="#2e3438",
                                  relief="flat", font=("Segoe UI", 10), activestyle="none")
        self.listbox.pack(fill="both", expand=True, padx=18, pady=(2, 10))

        self.status_var = tk.StringVar(value="Вставь ссылку (Ctrl+V в любой раскладке) и нажми «Скачать MP3»")
        tk.Label(root, textvariable=self.status_var, bg="#0d1011", fg=muted,
                 font=("Segoe UI", 9), anchor="w", wraplength=640, justify="left").pack(
            fill="x", padx=18, pady=(0, 14)
        )
        logging.info("App started. ADB=%s FFMPEG=%s", ADB_EXE, FFMPEG_EXE)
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

    def toggle_pause(self):
        self.paused = not self.paused
        if self.paused:
            self.pause_event.clear()
            self.pause_btn.config(text="Продолжить", bg="#e09f3e", fg="#0d1011")
            self.set_status("Пауза: новые загрузки и отправка приостановлены")
            logging.info("Paused by user")
        else:
            self.pause_event.set()
            self.pause_btn.config(text="Пауза", bg="#2a2f33", fg="#fafafa")
            self.set_status("Возобновлено")
            logging.info("Resumed by user")

    def set_status(self, text):
        self.root.after(0, lambda: self.status_var.set(text))

    def refresh_ui(self):
        files = sorted(DL_DIR.glob("*.mp3"), key=lambda x: x.stat().st_mtime, reverse=True)
        self.listbox.delete(0, tk.END)
        for p in files:
            self.listbox.insert(tk.END, p.name)

        self.queue_box.delete(0, tk.END)
        with self.lock:
            shown = [t for t in self.tasks if not t["done"] or t["has_issues"]]
            self.visible_tasks = shown
            for t in shown:
                self.queue_box.insert(tk.END, f"{t['state']}  —  {t['label']}  ({t['url']})")
            active_count = sum(1 for t in self.tasks if not t["done"])

        extra = f"  |  {self.push_progress}" if self.push_progress else ""
        self.counts_var.set(f"Обрабатывается: {active_count}  |  Готово: {len(files)}{extra}")

    def _schedule_refresh(self):
        self.root.after(0, self.refresh_ui)

    def open_task_details(self, event=None):
        sel = self.queue_box.curselection()
        if not sel:
            return
        idx = sel[0]
        with self.lock:
            if idx >= len(self.visible_tasks):
                return
            t = dict(self.visible_tasks[idx])
            skipped = list(self.visible_tasks[idx]["skipped"])

        win = tk.Toplevel(self.root)
        win.title("Детали загрузки")
        win.geometry("620x360")
        win.configure(bg="#0d1011")

        txt = tk.Text(win, bg="#1b1e20", fg="#fafafa", relief="flat",
                      font=("Consolas", 10), wrap="word", padx=12, pady=12)
        txt.pack(fill="both", expand=True, padx=14, pady=14)
        body = f"Ссылка:\n{t['url']}\n\nНазвание:\n{t['label']}\n\nСтатус:\n{t['state']}\n"
        if skipped:
            body += f"\nПропущенные / ошибки ({len(skipped)}):\n" + "\n".join(f"- {s}" for s in skipped)
        txt.insert("1.0", body)
        txt.config(state="disabled")

    def enqueue_urls(self, urls):
        for url in urls:
            with self.lock:
                self.task_seq += 1
                task = {
                    "id": self.task_seq,
                    "url": url,
                    "label": url,
                    "state": "⏳ В очереди",
                    "done": False,
                    "has_issues": False,
                    "skipped": [],
                }
                self.tasks.append(task)
            logging.info("Queued URL: %s", url)
            self.executor.submit(self._download, task)
        self.refresh_ui()

    def start_download(self):
        raw = self.url_var.get().strip()
        if not raw:
            self.set_status("Вставь ссылку на YouTube или SoundCloud")
            return
        urls = [u.strip() for u in raw.splitlines() if u.strip()]
        self.url_var.set("")
        self.enqueue_urls(urls)
        self.set_status(f"Добавлено в очередь: {len(urls)}. Можно вставлять следующую ссылку.")

    def retry_failed(self):
        with self.lock:
            failed = [t for t in self.tasks if t["has_issues"] and t["done"]]
            for t in failed:
                t["has_issues"] = False
            urls = [t["url"] for t in failed]
        if not urls:
            self.set_status("Нет задач с ошибками для повтора")
            return
        self.enqueue_urls(urls)
        self.set_status(f"Повторно запущено задач: {len(urls)}")

    def _download(self, task):
        def update_task(state, label=None, done=False):
            with self.lock:
                task["state"] = state
                if label:
                    task["label"] = label
                task["done"] = done
            self._schedule_refresh()

        self.pause_event.wait()

        def idx_prefix(info):
            if not info:
                return ""
            i = info.get("playlist_index")
            n = info.get("n_entries") or info.get("playlist_count")
            if i and n:
                return f"[{i}/{n}] "
            if i:
                return f"[{i}] "
            return ""

        def on_progress(d):
            self.pause_event.wait()
            st = d.get("status")
            info = d.get("info_dict") or {}
            title = info.get("title")
            pref = idx_prefix(info)
            if st == "downloading":
                total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
                dl = d.get("downloaded_bytes") or 0
                pct = f"{int(dl * 100 / total)}%" if total else "..."
                update_task(f"{pref}⬇ {pct}", title)
            elif st == "finished":
                update_task(f"{pref}⚙ Конвертация MP3...", title)

        def on_post(d):
            if d.get("status") == "started":
                info = d.get("info_dict") or {}
                update_task(f"{idx_prefix(info)}⚙ Обработка тегов...")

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
                "logger": TaskLogger(task, self._schedule_refresh),
                "progress_hooks": [on_progress],
                "postprocessor_hooks": [on_post],
            }
            if FFMPEG_EXE:
                ydl_opts["ffmpeg_location"] = str(Path(FFMPEG_EXE).parent)
            with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                ydl.download([task["url"]])

            n_skip = len(task["skipped"])
            if n_skip:
                update_task(f"⚠ Готово (пропущено: {n_skip})", done=True)
                self.set_status(f"Готово с пропусками ({n_skip}): {task['label']} — двойной клик для деталей")
            else:
                update_task("✅ Готово", done=True)
                self.set_status(f"Готово: {task['label']}")
            logging.info("Download finished: %s (skipped=%d)", task["url"], n_skip)
        except Exception as e:
            logging.exception("Download failed for %s", task["url"])
            task["has_issues"] = True
            task["skipped"].append(str(e))
            update_task(f"❌ Ошибка: {str(e)[:40]}", done=True)
            self.set_status(f"Ошибка скачивания (подробности в downloader.log): {e}")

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
                logging.warning("Push aborted: no ADB device")
                return
            sent = 0
            total = len(files)
            for idx, f in enumerate(files, 1):
                self.pause_event.wait()
                self.push_progress = f"Отправка: {idx}/{total}"
                self._schedule_refresh()
                self.set_status(f"Отправка ({idx}/{total}): {f.name}")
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
                    logging.info("Pushed (%d/%d): %s", idx, total, f.name)
                else:
                    logging.error("ADB push failed for %s: %s %s", f.name, r.stdout, r.stderr)
            subprocess.run([
                ADB_EXE, "shell", "content", "call",
                "--uri", "content://media/external/file",
                "--method", "scan_volume",
                "--arg", "external_primary",
            ], capture_output=True, text=True, creationflags=create_flags())
            self.set_status(f"Отправлено на телефон и проиндексировано: {sent}/{total}")
        except Exception as e:
            logging.exception("ADB push error")
            self.set_status(f"Ошибка ADB (подробности в downloader.log): {e}")
        finally:
            self.push_progress = ""
            self._schedule_refresh()
            self.root.after(0, lambda: self.push_btn.config(state="normal"))

    def start_cleanup(self):
        if not ADB_EXE:
            self.set_status("ADB не найден.")
            return
        self.clean_btn.config(state="disabled")
        self.set_status("Сверяем файлы с телефоном...")
        threading.Thread(target=self._cleanup, daemon=True).start()

    def _cleanup(self):
        try:
            res = subprocess.run([ADB_EXE, "devices"], capture_output=True, text=True,
                                 creationflags=create_flags())
            lines = [l for l in res.stdout.splitlines()[1:] if "\tdevice" in l]
            if not lines:
                self.set_status("Подключи телефон по USB, чтобы проверить какие треки уже там")
                return
            ls_res = subprocess.run([ADB_EXE, "shell", "ls -1 /storage/emulated/0/Music/"],
                                    capture_output=True, text=True, encoding="utf-8", errors="replace",
                                    creationflags=create_flags())
            on_phone = {line.strip() for line in ls_res.stdout.splitlines() if line.strip().endswith(".mp3")}
            removed = 0
            for f in list(DL_DIR.glob("*.mp3")):
                if f.name in on_phone:
                    f.unlink()
                    removed += 1
            logging.info("Cleanup removed %d local MP3 files already on phone", removed)
            self._schedule_refresh()
            self.set_status(f"Удалено с ПК (уже есть на телефоне): {removed}")
        except Exception as e:
            logging.exception("Cleanup error")
            self.set_status(f"Ошибка очистки: {e}")
        finally:
            self.root.after(0, lambda: self.clean_btn.config(state="normal"))


if __name__ == "__main__":
    root = tk.Tk()
    App(root)
    root.mainloop()
