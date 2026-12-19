"""Start the audio rendering and show how it is going. Run: python3 audio_render/window.py

The rendering is a separate program (render_worker.py), so a crash there can't take the window down.
The window starts it again if it crashes or goes quiet. Finished chapters are kept and skipped.
"""
import json
import subprocess
import sys
import threading
import time
from pathlib import Path

import wx

HERE = Path(__file__).resolve().parent
PYTHON = HERE.parent / "audio" / "env" / "bin" / "python"
QUIET_LIMIT = 300   # seconds without a finished sentence before the worker is started again
MOST_RESTARTS = 5   # without a chapter saved in between; after that it is not going to work


def clock(seconds):
    minutes = int(seconds // 60)
    days, hours = divmod(minutes // 60, 24)
    return f"{days} d {hours} h" if days else f"{hours} h {minutes % 60} min" if hours else f"{minutes} min"


class Window(wx.Frame):
    def __init__(self, options):
        super().__init__(None, title="Commentary audio", size=(640, 520))
        self.options = options
        self.worker = self.retry = None
        self.restarts = 0
        self.stopping = self.closing = False
        self.card = "..."
        self.reset()

        panel = wx.Panel(self)
        box = wx.BoxSizer(wx.VERTICAL)
        self.state = wx.StaticText(panel)
        self.state.SetFont(self.state.GetFont().Bold().Larger())
        box.Add(self.state, 0, wx.ALL | wx.EXPAND, 10)
        grid = wx.FlexGridSizer(cols=2, vgap=6, hgap=12)
        grid.AddGrowableCol(1)
        self.values = {}
        for label in ("Commentary", "Chapter", "Last sign of life", "Speed", "Time left", "Graphics card"):
            grid.Add(wx.StaticText(panel, label=label))
            self.values[label] = wx.StaticText(panel, label="-")
            grid.Add(self.values[label], 0, wx.EXPAND)
        box.Add(grid, 0, wx.LEFT | wx.RIGHT | wx.EXPAND, 10)
        self.chapter_label, self.chapter_bar = wx.StaticText(panel), wx.Gauge(panel, range=1000)
        self.total_label, self.total_bar = wx.StaticText(panel), wx.Gauge(panel, range=1000)
        for item in (self.chapter_label, self.chapter_bar, self.total_label, self.total_bar):
            box.Add(item, 0, wx.LEFT | wx.RIGHT | wx.TOP | wx.EXPAND, 10)
        self.log = wx.TextCtrl(panel, style=wx.TE_MULTILINE | wx.TE_READONLY | wx.HSCROLL)
        box.Add(self.log, 1, wx.ALL | wx.EXPAND, 10)
        row = wx.BoxSizer(wx.HORIZONTAL)
        self.start_button = wx.Button(panel, label="Start")
        self.later_button = wx.Button(panel, label="Stop after this chapter")
        self.stop_button = wx.Button(panel, label="Stop now")
        for button, action in ((self.start_button, self.on_start), (self.later_button, self.on_later),
                               (self.stop_button, self.on_stop)):
            button.Bind(wx.EVT_BUTTON, action)
            row.Add(button, 0, wx.RIGHT, 8)
        box.Add(row, 0, wx.LEFT | wx.RIGHT | wx.BOTTOM, 10)
        panel.SetSizer(box)

        self.Bind(wx.EVT_CLOSE, self.on_close)
        self.timer = wx.Timer(self)
        self.Bind(wx.EVT_TIMER, self.on_timer, self.timer)
        self.timer.Start(1000)
        threading.Thread(target=self.watch_card, daemon=True).start()
        self.start()

    def reset(self):
        self.plan = {"chapters": 0, "done": 0, "size": 0, "size_done": 0}
        self.failed = 0
        self.now = {"size": 0, "done": 0, "total": 0, "sound": 0}
        self.made = {"size": 0, "took": 0, "sound": 0}
        self.chapter_began = self.last_sign = time.monotonic()
        self.error = ""

    # The worker

    def start(self):
        self.reset()
        self.stopping = False
        if not PYTHON.exists():
            return self.ended(None, "The voice is not set up yet. Run: bash audio_render/setup.sh")
        # systemd-inhibit keeps the computer from going to sleep while the worker runs.
        command = ["systemd-inhibit", "--what=sleep:idle", "--who=Commentary audio", "--why=Rendering audio",
                   str(PYTHON), "-u", str(HERE / "render_worker.py"), *self.options]
        worker = self.worker = subprocess.Popen(command, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                                stderr=subprocess.STDOUT, text=True, errors="replace")
        threading.Thread(target=self.listen, args=(worker,), daemon=True).start()
        self.show("Starting")
        self.buttons(True)

    def listen(self, worker):
        """On its own thread: wx may only be touched from the main one, hence CallAfter."""
        for line in worker.stdout:
            wx.CallAfter(self.on_message, worker, line)
        wx.CallAfter(self.ended, worker, "", worker.wait())

    def order(self, text):
        try:
            self.worker.stdin.write(text + "\n")
            self.worker.stdin.flush()
        except (OSError, ValueError, AttributeError):
            pass  # it has already ended

    def on_message(self, worker, line):
        if worker is not self.worker or not self:
            return
        try:
            message = json.loads(line)
            kind = message["kind"]
        except (ValueError, TypeError, KeyError):
            return self.add_line(line.rstrip())  # an error from Python or the graphics card library
        self.last_sign = time.monotonic()
        if kind == "log":
            self.add_line(message["line"])
        elif kind == "plan":
            self.plan = message
        elif kind == "chapter":
            self.now = {"size": message["size"], "done": 0, "total": 0, "sound": 0}
            self.chapter_began = time.monotonic()
            self.values["Commentary"].SetLabel(message["title"])
            self.values["Chapter"].SetLabel(message["place"])
            if not self.stopping:
                self.show("Rendering")
        elif kind == "sentence":
            self.now.update(done=message["done"], total=message["total"], sound=message["sound"])
        elif kind == "saved":
            self.restarts = 0
            self.plan["done"] += 1
            self.plan["size_done"] += message["size"]
            for key in self.made:
                self.made[key] += message[key]
            self.now = {"size": 0, "done": 0, "total": 0, "sound": 0}
        elif kind == "failed":
            self.failed += 1
            self.now = {"size": 0, "done": 0, "total": 0, "sound": 0}
        elif kind == "error":
            self.error = message["message"]

    def ended(self, worker, problem="", code=0):
        if worker is not self.worker or not self:
            return
        self.worker = None
        if self.closing:
            return self.Destroy()
        problem = problem or self.error
        if not problem and code and not self.stopping:
            self.restarts += 1
            if self.restarts <= MOST_RESTARTS:
                wait = 10 * self.restarts
                self.add_line(f"The renderer ended unexpectedly. Starting it again in {wait} seconds.")
                self.show("Starting again soon")
                self.retry = wx.CallLater(wait * 1000, self.start)
                return
            problem = f"It ended unexpectedly {self.restarts} times without finishing a chapter."
        left = self.plan["chapters"] - self.plan["done"]
        self.show(f"Problem: {problem}" if problem else "All chapters are made" if self.plan["chapters"] and not left
                  else f"Stopped, {self.failed} failed" if self.failed else "Stopped")
        self.buttons(False)

    # What the window shows

    def show(self, text):
        self.state.SetLabel(text)
        self.state.SetForegroundColour(wx.Colour(190, 30, 30) if text.startswith("Problem") else wx.NullColour)

    def buttons(self, running):
        self.start_button.Enable(not running)
        self.later_button.Enable(running)
        self.stop_button.Enable(running)

    def add_line(self, line):
        if self.log.GetLastPosition() > 200_000:  # the whole log is in audio/render.log
            self.log.Remove(0, 100_000)
        self.log.AppendText(line + "\n")

    def watch_card(self):
        while True:
            try:
                answer = subprocess.run(
                    ["nvidia-smi", "--query-gpu=utilization.gpu,temperature.gpu,memory.used", "--format=csv,noheader,nounits"],
                    capture_output=True, text=True, timeout=10).stdout.split("\n")[0].split(", ")
                self.card = "{}% busy, {} °C, {} MB in use".format(*answer)
            except (OSError, subprocess.SubprocessError, IndexError):
                self.card = "not known"
            time.sleep(3)

    def on_timer(self, _):
        self.values["Graphics card"].SetLabel(self.card)
        if not self.worker:
            return
        quiet = time.monotonic() - self.last_sign
        self.values["Last sign of life"].SetLabel(f"{quiet:.0f} seconds ago")
        if quiet > QUIET_LIMIT:
            self.add_line(f"Nothing for {QUIET_LIMIT} seconds, so the renderer is being started again.")
            self.last_sign = time.monotonic()
            self.kill_worker()

        now, plan = self.now, self.plan
        part = now["done"] / now["total"] if now["total"] else 0
        self.chapter_bar.SetValue(int(1000 * part))
        self.chapter_label.SetLabel(f"This chapter: sentence {now['done']} of {now['total']}")
        size_done = plan["size_done"] + part * now["size"]
        self.total_bar.SetValue(int(1000 * size_done / plan["size"]) if plan["size"] else 0)
        percent = 100 * size_done / plan["size"] if plan["size"] else 0
        self.total_label.SetLabel(f"Everything: {plan['done']:,} of {plan['chapters']:,} chapters ({percent:.2f}%)"
                                  + (f", {self.failed} failed" if self.failed else ""))
        took = self.made["took"] + (time.monotonic() - self.chapter_began if now["total"] else 0)
        size = self.made["size"] + part * now["size"]
        if took > 20 and size:
            self.values["Speed"].SetLabel(f"{(self.made['sound'] + now['sound']) / took:.1f} times faster than speech")
            self.values["Time left"].SetLabel("about " + clock((plan["size"] - size_done) * took / size))

    # Buttons

    def kill_worker(self):
        """By force. The worker is the child of systemd-inhibit, which then ends by itself."""
        subprocess.run(["pkill", "-KILL", "-P", str(self.worker.pid)])

    def on_start(self, _):
        self.restarts = 0
        self.start()

    def cancel_retry(self):
        """Between a crash and the next start there is no worker to send an order to."""
        if self.retry:
            self.retry.Stop()
            self.retry = None
        self.show("Stopped")
        self.buttons(False)

    def on_later(self, _):
        if not self.worker:
            return self.cancel_retry()
        self.stopping = True
        self.later_button.Disable()
        self.show("Stopping after this chapter")
        self.order("stop after chapter")

    def on_stop(self, _):
        if not self.worker:
            return self.cancel_retry()
        self.stopping = True
        self.buttons(True)
        self.stop_button.Disable()
        self.later_button.Disable()
        self.show("Stopping")
        self.order("stop")

    def on_close(self, event):
        if not self.worker:
            self.cancel_retry()
            return self.Destroy()
        question = "Stop rendering and close? Finished chapters are kept; the current one starts over next time."
        if event.CanVeto() and wx.MessageBox(question, "Commentary audio", wx.YES_NO | wx.ICON_QUESTION, self) != wx.YES:
            return event.Veto()
        self.closing = True
        self.on_stop(None)
        if event.CanVeto():
            event.Veto()  # ended() closes the window once the worker has stopped


if __name__ == "__main__":
    app = wx.App()
    Window(sys.argv[1:]).Show()
    app.MainLoop()
