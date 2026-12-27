/* QalamNotes Desktop / MacBook Companion App (v1.3.0)
 * Continuous vertically stacked pages + unified text & stylus ink + Gemini meetings + Google Drive sync.
 * 100% compatible with Android QalamNotes JSON schema & Google Drive QalamNotes_Sync folder.
 */
(() => {
  const STORAGE_KEY = "qalamnotes_desktop_v12";
  const PREFS_KEY = "qalamnotes_desktop_prefs_v12";
  const SYNC_FOLDER_NAME = "QalamNotes_Sync";
  const FOLDERS_FILE = "folders_index.json";
  const INK_COLORS = ["#0F172A", "#2563EB", "#DC2626", "#059669", "#7C3AED", "#EA580C", "#0891B2", "#FACC15", "#FFFFFF"];

  const uid = () => crypto.randomUUID ? crypto.randomUUID() : "id-" + Date.now() + "-" + Math.random().toString(16).slice(2);
  const nowMs = () => Date.now();

  let prefs = Object.assign({
    lang: "ar",
    theme: "light",
    geminiApiKey: "",
    geminiModel: "gemini-2.5-flash",
    meetingLang: "AUTO",
    driveClientId: "",
    driveEmail: "",
    deviceId: uid()
  }, JSON.parse(localStorage.getItem(PREFS_KEY) || "{}"));

  let state = JSON.parse(localStorage.getItem(STORAGE_KEY) || "null") || {
    folders: [
      { id: "f-work", name: "الدراسة والعمل", colorHex: "#2563EB", iconName: "folder", sortOrder: 0, createdAt: nowMs(), updatedAt: nowMs(), isDeleted: false },
      { id: "f-personal", name: "أفكار شخصية", colorHex: "#059669", iconName: "folder", sortOrder: 1, createdAt: nowMs(), updatedAt: nowMs(), isDeleted: false }
    ],
    notes: [
      {
        id: uid(),
        title: "أهلاً بك في قلم نوتس للكمبيوتر والماك ✍️",
        bodyText: "هذه النسخة تعمل على MacBook و Windows و Linux وتستخدم نفس صيغة بيانات تطبيق أندرويد (Google Drive QalamNotes_Sync).\n\n• صفحات متتابعة رأسياً تحت بعضها: اسحب لفوق أو اكتب لآخر الصفحة وتظهر الصفحة التالية أوتوماتيك!\n• اكتب نصاً وبالقلم على نفس الصفحة الواحدة (⌨ نص / ✒ قلم)\n• سجّل اجتماعاتك وحوّلها لنص وملخص ومهام عبر Google Gemini (عربي وإنجليزي)\n• اربط Google Drive لمزامنة ملاحظاتك تلقائياً بين الموبايل والتابلت والماك بوك!",
        checklist: [
          { id: uid(), text: "إضافة مفتاح Google Gemini API من الإعدادات", isChecked: false, indentLevel: 0 },
          { id: uid(), text: "تجربة الكتابة والسحب لتظهر الصفحة التالية تلقائياً", isChecked: false, indentLevel: 0 }
        ],
        folderId: "f-work",
        tagNames: ["دليل"],
        isPinned: true, isFavorite: true, isLocked: false, isArchived: false, isDeleted: false,
        pageTemplate: "LINED", paperColorHex: "#FCF7EE", pageCount: 2, ocrText: "",
        audioAttachments: [], imageAttachments: [], strokes: [],
        createdAt: nowMs(), updatedAt: nowMs(), syncVersion: 1, deviceId: prefs.deviceId,
        isDirty: true, driveFileId: null
      }
    ]
  };

  let filter = { mode: "ALL", folderId: null };
  let activeNoteId = state.notes[0]?.id || null;
  let openTabIds = activeNoteId ? [activeNoteId] : [];
  let activeTab = "page";
  let inputMode = "TEXT";
  let activePenTool = "FOUNTAIN";
  let activeInkColor = INK_COLORS[0];
  let activePenWidth = 5;
  let strokeUndoStack = [];
  let driveAccessToken = null;
  let mediaRecorder = null;
  let recordingChunks = [];
  let recordingStartMs = 0;
  let recordingTimer = null;
  let sessionAudioBlobs = {};
  let autoAppendGuardCount = 0;

  const $ = (id) => document.getElementById(id);

  const saveState = () => localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  const savePrefs = () => localStorage.setItem(PREFS_KEY, JSON.stringify(prefs));

  const toast = (msg) => {
    const el = $("toast");
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(toast._t);
    toast._t = setTimeout(() => el.classList.remove("show"), 3200);
  };

  const applyThemeAndLang = () => {
    document.documentElement.dataset.theme = prefs.theme;
    document.documentElement.lang = prefs.lang;
    document.documentElement.dir = prefs.lang === "ar" ? "rtl" : "ltr";
    const ar = prefs.lang === "ar";
    $("brandTitle").textContent = ar ? "قلم نوتس" : "QalamNotes";
    $("accountBadge").textContent = prefs.driveEmail || (ar ? "محفوظ محلياً" : "Saved locally");
    $("newNoteBtn").textContent = ar ? "+ جديد" : "+ New";
    $("addPageTopBtn").textContent = ar ? "＋ صفحة" : "＋ Page";
    $("searchInput").placeholder = ar ? "ابحث في الملاحظات والوسوم..." : "Search notes & tags...";
    $("noteTitle").placeholder = ar ? "عنوان الملاحظة..." : "Note title...";
    $("tabPage").textContent = ar ? "📄 الصفحات (نص + قلم)" : "📄 Pages (Text + Pen)";
    $("tabChecklist").textContent = ar ? "☑ المهام" : "☑ Tasks";
    $("tabMeetings").textContent = ar ? "🎙 الاجتماعات (Gemini)" : "🎙 Meetings (Gemini)";
    $("modeTextBtn").textContent = ar ? "⌨ نص" : "⌨ Text";
    $("modePenBtn").textContent = ar ? "✒ قلم" : "✒ Pen";
    $("recordMeetingBtn").textContent = mediaRecorder ? (ar ? "⏹ إيقاف" : "⏹ Stop") : (ar ? "🎙 تسجيل اجتماع" : "🎙 Record");
    $("syncBtn").textContent = ar ? "☁️ مزامنة" : "☁️ Sync";
    $("settingsTitle").textContent = ar ? "الإعدادات والمزامنة" : "Settings & Sync";
  };

  const activeNote = () => state.notes.find((n) => n.id === activeNoteId) || null;

  const ensurePageCount = (note) => {
    const maxStrokeIdx = (note.strokes || []).reduce((m, s) => Math.max(m, s.pageIndex || 0), 0);
    note.pageCount = Math.max(note.pageCount || 1, maxStrokeIdx + 1, 1);
    return note.pageCount;
  };

  const markDirty = (note) => {
    note.updatedAt = nowMs();
    note.syncVersion = (note.syncVersion || 0) + 1;
    note.isDirty = true;
    note.deviceId = prefs.deviceId;
    saveState();
  };

  const pageHasContent = (note, pageIndex) => {
    if (pageIndex === 0 && (note.bodyText || "").trim().length > 0) return true;
    return (note.strokes || []).some((s) => (s.pageIndex || 0) === pageIndex);
  };

  const appendNewPage = (scrollIntoView = false) => {
    const n = activeNote();
    if (!n) return;
    ensurePageCount(n);
    n.pageCount += 1;
    markDirty(n);
    renderStackedPages();
    updatePageIndicator();
    if (scrollIntoView) {
      const sheets = document.querySelectorAll(".page-sheet");
      sheets[sheets.length - 1]?.scrollIntoView({ behavior: "smooth", block: "start" });
    }
    toast(prefs.lang === "ar" ? `تمت إضافة صفحة ${n.pageCount}` : `Added page ${n.pageCount}`);
  };

  const updatePageIndicator = () => {
    const n = activeNote();
    if (!n) return;
    const total = ensurePageCount(n);
    const stage = $("unifiedStage");
    const sheets = Array.from(document.querySelectorAll(".page-sheet"));
    let current = 1;
    if (sheets.length) {
      const stRect = stage.getBoundingClientRect();
      for (let i = 0; i < sheets.length; i++) {
        const r = sheets[i].getBoundingClientRect();
        if (r.top <= stRect.top + stRect.height * 0.45) {
          current = i + 1;
        }
      }
    }
    $("pageIndicator").textContent = `${current} / ${total}`;
  };

  const renderSidebar = () => {
    const ar = prefs.lang === "ar";
    const nav = $("sidebarNav");
    const countAll = state.notes.filter((n) => !n.isDeleted && !n.isArchived).length;
    const countTrash = state.notes.filter((n) => n.isDeleted).length;
    let html = `
      <button class="nav-item ${filter.mode === "ALL" ? "active" : ""}" data-f="ALL"><span>📝 ${ar ? "كل الملاحظات" : "All notes"}</span><span>${countAll}</span></button>
      <button class="nav-item ${filter.mode === "PINNED" ? "active" : ""}" data-f="PINNED"><span>📌 ${ar ? "المثبتة" : "Pinned"}</span></button>
      <button class="nav-item ${filter.mode === "FAV" ? "active" : ""}" data-f="FAV"><span>❤️ ${ar ? "المفضلة" : "Favorites"}</span></button>
      <div class="divider"></div>
      <div class="nav-section"><span>${ar ? "المجلدات" : "Folders"}</span><button class="btn" id="addFolderBtn" style="padding:2px 7px;">+</button></div>
    `;
    state.folders.filter((f) => !f.isDeleted).forEach((f) => {
      const c = state.notes.filter((n) => !n.isDeleted && !n.isArchived && n.folderId === f.id).length;
      html += `<button class="nav-item ${filter.mode === "FOLDER" && filter.folderId === f.id ? "active" : ""}" data-f="FOLDER" data-id="${f.id}"><span><span style="color:${f.colorHex};">●</span> ${escapeHtml(f.name)}</span><span>${c}</span></button>`;
    });
    html += `
      <div class="divider"></div>
      <button class="nav-item ${filter.mode === "ARCHIVE" ? "active" : ""}" data-f="ARCHIVE"><span>🗄 ${ar ? "الأرشيف" : "Archive"}</span></button>
      <button class="nav-item ${filter.mode === "TRASH" ? "active" : ""}" data-f="TRASH"><span>🗑 ${ar ? "سلة المهملات" : "Trash"}</span><span>${countTrash || ""}</span></button>
      <div class="divider"></div>
      <button class="nav-item" id="openSettingsNav"><span>⚙️ ${ar ? "الإعدادات و Gemini و Drive" : "Settings, Gemini & Drive"}</span></button>
    `;
    nav.innerHTML = html;
    nav.querySelectorAll("[data-f]").forEach((btn) => {
      btn.onclick = () => {
        filter = { mode: btn.dataset.f, folderId: btn.dataset.id || null };
        renderAll();
      };
    });
    const addFolder = $("addFolderBtn");
    if (addFolder) {
      addFolder.onclick = () => {
        const name = prompt(ar ? "اسم المجلد الجديد:" : "New folder name:");
        if (name && name.trim()) {
          state.folders.push({ id: uid(), name: name.trim(), colorHex: "#2563EB", iconName: "folder", sortOrder: state.folders.length, createdAt: nowMs(), updatedAt: nowMs(), isDeleted: false });
          saveState();
          renderSidebar();
        }
      };
    }
    $("openSettingsNav").onclick = openSettings;
  };

  const filteredNotes = () => {
    const q = $("searchInput").value.trim().toLowerCase();
    return state.notes
      .filter((n) => {
        if (filter.mode === "ALL" && (n.isDeleted || n.isArchived)) return false;
        if (filter.mode === "PINNED" && (n.isDeleted || n.isArchived || !n.isPinned)) return false;
        if (filter.mode === "FAV" && (n.isDeleted || n.isArchived || !n.isFavorite)) return false;
        if (filter.mode === "FOLDER" && (n.isDeleted || n.isArchived || n.folderId !== filter.folderId)) return false;
        if (filter.mode === "ARCHIVE" && (n.isDeleted || !n.isArchived)) return false;
        if (filter.mode === "TRASH" && !n.isDeleted) return false;
        if (!q) return true;
        return (n.title || "").toLowerCase().includes(q) ||
          (n.bodyText || "").toLowerCase().includes(q) ||
          (n.ocrText || "").toLowerCase().includes(q);
      })
      .sort((a, b) => (b.isPinned ? 1 : 0) - (a.isPinned ? 1 : 0) || b.updatedAt - a.updatedAt);
  };

  const renderNotesList = () => {
    const ar = prefs.lang === "ar";
    const list = $("notesList");
    const items = filteredNotes();
    $("listHeading").textContent = filter.mode === "TRASH" ? (ar ? "السلة" : "Trash")
      : filter.mode === "ARCHIVE" ? (ar ? "الأرشيف" : "Archive")
      : filter.mode === "PINNED" ? (ar ? "المثبتة" : "Pinned")
      : filter.mode === "FAV" ? (ar ? "المفضلة" : "Favorites")
      : filter.mode === "FOLDER" ? (state.folders.find((f) => f.id === filter.folderId)?.name || "")
      : (ar ? "كل الملاحظات" : "All notes");

    if (!items.length) {
      list.innerHTML = `<div style="text-align:center;color:var(--muted);padding:32px 12px;font-size:13px;">${ar ? "لا توجد ملاحظات" : "No notes yet"}</div>`;
      return;
    }

    list.innerHTML = items.map((n) => {
      const done = (n.checklist || []).filter((c) => c.isChecked).length;
      const tot = (n.checklist || []).length;
      const pages = ensurePageCount(n);
      const badges = [
        n.isPinned ? "📌" : "",
        n.isFavorite ? "❤️" : "",
        pages > 1 ? `📄${pages}` : "",
        (n.strokes || []).length ? "✒" : "",
        (n.audioAttachments || []).length ? "🎙" : "",
        tot ? `☑ ${done}/${tot}` : ""
      ].filter(Boolean).join(" ");
      const dateStr = new Date(n.updatedAt).toLocaleDateString(ar ? "ar-EG" : "en-US", { month: "short", day: "numeric" });
      return `
        <div class="note-card ${n.id === activeNoteId ? "active" : ""}" data-id="${n.id}" style="background:${n.paperColorHex || "var(--surface)"};color:#0f172a;">
          <h3>${escapeHtml(n.title || (ar ? "بدون عنوان" : "Untitled"))}</h3>
          <p>${escapeHtml(n.bodyText || "")}</p>
          <div class="note-meta">
            <span>${dateStr} ${badges}</span>
            <span>${n.driveFileId && !n.isDirty ? "☁️✓" : "●"}</span>
          </div>
        </div>
      `;
    }).join("");

    list.querySelectorAll(".note-card").forEach((card) => {
      card.onclick = () => {
        openNoteInTab(card.dataset.id);
      };
    });
  };

  const openNoteInTab = (id) => {
    if (!id) return;
    if (!openTabIds.includes(id)) {
      if (openTabIds.length >= 12) openTabIds.shift();
      openTabIds.push(id);
    }
    activeNoteId = id;
    strokeUndoStack = [];
    autoAppendGuardCount = 0;
    renderAll();
  };

  const closeOpenTab = (id) => {
    const idx = openTabIds.indexOf(id);
    if (idx === -1) return;
    openTabIds = openTabIds.filter((x) => x !== id);
    if (activeNoteId === id) {
      activeNoteId = openTabIds.length ? openTabIds[Math.min(idx, openTabIds.length - 1)] : null;
    }
    renderAll();
  };

  const renderOpenTabsBar = () => {
    const bar = $("openTabsBar");
    if (!bar) return;
    const ar = prefs.lang === "ar";
    // Prune any deleted/missing IDs
    openTabIds = openTabIds.filter((id) => state.notes.some((n) => n.id === id));
    if (activeNoteId && !openTabIds.includes(activeNoteId)) openTabIds.push(activeNoteId);

    bar.innerHTML = openTabIds.map((id) => {
      const n = state.notes.find((x) => x.id === id);
      const label = n?.title?.trim() || (ar ? "بدون عنوان" : "Untitled");
      const dot = n?.paperColorHex || "#2563EB";
      return `
        <div class="open-tab ${id === activeNoteId ? "active" : ""}" data-tab-note="${id}" title="${escapeHtml(label)}">
          <span class="tab-dot" style="background:${dot};"></span>
          <span class="tab-label">${escapeHtml(label)}</span>
          <button class="tab-close" data-close-tab="${id}" title="${ar ? "إغلاق" : "Close"}">×</button>
        </div>
      `;
    }).join("") + `<button class="new-tab-btn" id="newTabBtn" title="${ar ? "ملاحظة جديدة في تاب" : "New note tab"}">＋</button>`;

    bar.querySelectorAll("[data-tab-note]").forEach((el) => {
      el.onclick = (e) => {
        if (e.target.closest("[data-close-tab]")) return;
        openNoteInTab(el.dataset.tabNote);
      };
    });
    bar.querySelectorAll("[data-close-tab]").forEach((btn) => {
      btn.onclick = (e) => {
        e.stopPropagation();
        closeOpenTab(btn.dataset.closeTab);
      };
    });
    $("newTabBtn").onclick = () => $("newNoteBtn").click();
  };

  const renderEditor = () => {
    const n = activeNote();
    if (!n) return;
    $("noteTitle").value = n.title || "";
    $("templateSelect").value = n.pageTemplate || "LINED";
    $("paperColorPicker").value = n.paperColorHex || "#FFFFFF";
    $("pinBtn").classList.toggle("active", !!n.isPinned);
    $("favBtn").textContent = n.isFavorite ? "❤️" : "♡";

    renderStackedPages();
    updatePageIndicator();
    renderChecklist();
    renderRecordings();
  };

  const renderStackedPages = () => {
    const n = activeNote();
    const stack = $("pagesStack");
    if (!n) { stack.innerHTML = ""; return; }
    const total = ensurePageCount(n);
    const ar = prefs.lang === "ar";
    const templateClass = n.pageTemplate === "GRID" ? "paper-grid"
      : n.pageTemplate === "DOTTED" ? "paper-dotted"
      : n.pageTemplate === "BLANK" ? "" : "paper-lined";
    const bgHex = n.paperColorHex || "#FFFFFF";
    const hex = bgHex.replace("#", "");
    const lum = (0.299 * (parseInt(hex.slice(0, 2), 16) || 255) +
      0.587 * (parseInt(hex.slice(2, 4), 16) || 255) +
      0.114 * (parseInt(hex.slice(4, 6), 16) || 255)) / 255;
    const inkColor = lum < 0.4 ? "#F1F5F9" : "#0F172A";
    const badgeStyle = lum < 0.4
      ? "background:rgba(255,255,255,0.16);color:#F1F5F9;"
      : "background:rgba(15,23,42,0.08);color:#334155;";

    stack.innerHTML = "";

    for (let p = 0; p < total; p++) {
      const sheet = document.createElement("div");
      sheet.className = `page-sheet ${templateClass}`;
      sheet.dataset.pageIndex = String(p);
      sheet.style.backgroundColor = bgHex;

      if (p === 0) {
        const ta = document.createElement("textarea");
        ta.className = "text-layer";
        ta.id = "noteBody";
        ta.placeholder = ar
          ? "اكتب ملاحظاتك هنا أو بدّل لوضع القلم للرسم على نفس الصفحة..."
          : "Type here or switch to Pen to draw on the same page...";
        ta.value = n.bodyText || "";
        ta.style.color = inkColor;
        ta.oninput = (e) => {
          n.bodyText = e.target.value;
          markDirty(n);
          // Expand first page smoothly when typing long notes
          const extra = Math.max(760, e.target.scrollHeight + 80);
          sheet.style.minHeight = extra + "px";
          redrawPageCanvas(canvas, p, n);
        };
        sheet.appendChild(ta);
      }

      const canvas = document.createElement("canvas");
      canvas.className = `ink-canvas ${inputMode === "PEN" ? "drawing" : "pass-through"}`;
      canvas.dataset.pageIndex = String(p);
      bindCanvasEvents(canvas, p);
      sheet.appendChild(canvas);

      const badge = document.createElement("div");
      badge.className = "page-badge";
      badge.style.cssText = badgeStyle;
      badge.textContent = `${p + 1} / ${total}`;
      sheet.appendChild(badge);

      stack.appendChild(sheet);
      setTimeout(() => redrawPageCanvas(canvas, p, n), 0);
    }

    // Trailing dashed "Next page" card at the bottom of the vertical stack
    const addCard = document.createElement("button");
    addCard.className = "add-page-card";
    addCard.type = "button";
    addCard.textContent = ar ? `＋ إضافة صفحة جديدة (${total + 1})` : `＋ Add next page (${total + 1})`;
    addCard.onclick = () => appendNewPage(true);
    stack.appendChild(addCard);
  };

  const redrawAllCanvases = () => {
    const n = activeNote();
    if (!n) return;
    document.querySelectorAll(".ink-canvas").forEach((canvas) => {
      const pIdx = Number(canvas.dataset.pageIndex || 0);
      canvas.className = `ink-canvas ${inputMode === "PEN" ? "drawing" : "pass-through"}`;
      redrawPageCanvas(canvas, pIdx, n);
    });
  };

  const redrawPageCanvas = (canvas, pageIndex, note) => {
    const sheet = canvas.parentElement;
    if (!sheet) return;
    const dpr = window.devicePixelRatio || 1;
    const w = sheet.clientWidth || 800;
    const h = sheet.scrollHeight || 760;
    canvas.style.width = w + "px";
    canvas.style.height = h + "px";
    canvas.width = Math.round(w * dpr);
    canvas.height = Math.round(h * dpr);
    const ctx = canvas.getContext("2d");
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, w, h);

    const strokes = (note.strokes || []).filter((s) => (s.pageIndex || 0) === pageIndex);
    strokes.filter((s) => s.tool === "HIGHLIGHTER").forEach((s) => drawStroke(ctx, s));
    strokes.filter((s) => s.tool !== "HIGHLIGHTER").forEach((s) => drawStroke(ctx, s));
  };

  const drawStroke = (ctx, stroke) => {
    const pts = stroke.points || [];
    if (!pts.length) return;
    ctx.save();
    const colorHex = typeof stroke.colorInt === "number"
      ? "#" + (stroke.colorInt & 0xFFFFFF).toString(16).padStart(6, "0")
      : (stroke.colorHex || "#0F172A");
    ctx.strokeStyle = colorHex;
    ctx.globalAlpha = stroke.tool === "HIGHLIGHTER" ? 0.36 : (stroke.alpha ?? 1);
    ctx.lineCap = stroke.tool === "HIGHLIGHTER" || stroke.tool === "MARKER" ? "square" : "round";
    ctx.lineJoin = "round";
    ctx.lineWidth = stroke.tool === "HIGHLIGHTER" ? Math.max(18, stroke.width * 3) : stroke.width;
    ctx.beginPath();
    ctx.moveTo(pts[0].x, pts[0].y);
    for (let i = 1; i < pts.length - 1; i++) {
      const mx = (pts[i].x + pts[i + 1].x) / 2;
      const my = (pts[i].y + pts[i + 1].y) / 2;
      ctx.quadraticCurveTo(pts[i].x, pts[i].y, mx, my);
    }
    const last = pts[pts.length - 1];
    ctx.lineTo(last.x, last.y);
    ctx.stroke();
    ctx.restore();
  };

  const hexToArgbInt = (hex) => (0xFF000000 | parseInt(hex.replace("#", ""), 16)) >> 0;

  const bindCanvasEvents = (canvas, pageIndex) => {
    let drawing = false;
    let pts = [];
    const getPt = (e) => {
      const rect = canvas.getBoundingClientRect();
      return { x: e.clientX - rect.left, y: e.clientY - rect.top, pressure: e.pressure || 0.5, tilt: 0, t: Date.now() };
    };
    canvas.addEventListener("pointerdown", (e) => {
      if (inputMode !== "PEN" && e.pointerType !== "pen") return;
      const n = activeNote();
      if (!n) return;
      drawing = true;
      canvas.setPointerCapture(e.pointerId);
      const pt = getPt(e);
      if (activePenTool === "ERASER_STROKE") {
        strokeUndoStack.push(JSON.stringify(n.strokes || []));
        n.strokes = (n.strokes || []).filter((s) =>
          (s.pageIndex || 0) !== pageIndex ||
          !(s.points || []).some((p) => Math.hypot(p.x - pt.x, p.y - pt.y) < 22)
        );
        markDirty(n);
        redrawPageCanvas(canvas, pageIndex, n);
      } else {
        pts = [pt];
      }
    });
    canvas.addEventListener("pointermove", (e) => {
      if (!drawing) return;
      const n = activeNote();
      if (!n) return;
      const pt = getPt(e);
      if (activePenTool === "ERASER_STROKE") {
        n.strokes = (n.strokes || []).filter((s) =>
          (s.pageIndex || 0) !== pageIndex ||
          !(s.points || []).some((p) => Math.hypot(p.x - pt.x, p.y - pt.y) < 22)
        );
        redrawPageCanvas(canvas, pageIndex, n);
        return;
      }
      pts.push(pt);
      drawStroke(canvas.getContext("2d"), {
        tool: activePenTool,
        colorInt: hexToArgbInt(activeInkColor),
        width: activePenWidth,
        alpha: 1,
        points: pts.slice(-3)
      });
    });
    const finish = () => {
      if (!drawing) return;
      drawing = false;
      const n = activeNote();
      if (!n) return;
      if (activePenTool !== "ERASER_STROKE" && pts.length > 0) {
        strokeUndoStack.push(JSON.stringify(n.strokes || []));
        const maxStrokeY = Math.max(...pts.map((p) => p.y));
        const sheetH = canvas.parentElement?.scrollHeight || 760;
        n.strokes = n.strokes || [];
        n.strokes.push({
          id: uid(),
          pageIndex,
          tool: activePenTool,
          colorInt: hexToArgbInt(activeInkColor),
          width: activePenTool === "HIGHLIGHTER" ? activePenWidth * 3.4 : activePenWidth,
          alpha: activePenTool === "HIGHLIGHTER" ? 0.4 : 1,
          points: pts,
          isShapeSnapped: false
        });
        pts = [];
        markDirty(n);
        redrawPageCanvas(canvas, pageIndex, n);

        // Automatically reveal the next page if user writes near the bottom edge of the last page!
        if (pageIndex === ensurePageCount(n) - 1 && maxStrokeY > sheetH * 0.85) {
          appendNewPage(false);
        }
      } else if (activePenTool === "ERASER_STROKE") {
        markDirty(n);
      }
    };
    canvas.addEventListener("pointerup", finish);
    canvas.addEventListener("pointercancel", finish);
  };

  // Auto-append next page when scrolling past the end of the last non-empty page!
  const initScrollAutoPagination = () => {
    const stage = $("unifiedStage");
    stage.addEventListener("scroll", () => {
      updatePageIndicator();
      const n = activeNote();
      if (!n || activeTab !== "page") return;
      const nearBottom = stage.scrollTop + stage.clientHeight >= stage.scrollHeight - 24;
      const total = ensurePageCount(n);
      if (nearBottom && autoAppendGuardCount !== total && pageHasContent(n, total - 1)) {
        autoAppendGuardCount = total;
        appendNewPage(false);
      }
    }, { passive: true });
  };

  const renderChecklist = () => {
    const n = activeNote();
    const box = $("checklistItems");
    if (!n) return;
    const list = n.checklist || [];
    if (!list.length) {
      box.innerHTML = `<div style="color:var(--muted);font-size:13px;padding:12px 0;">${prefs.lang === "ar" ? "لا توجد مهام بعد" : "No tasks yet"}</div>`;
      return;
    }
    box.innerHTML = list.map((c) => `
      <div class="checklist-row ${c.isChecked ? "done" : ""}">
        <input type="checkbox" ${c.isChecked ? "checked" : ""} data-cid="${c.id}" />
        <span style="flex:1;">${escapeHtml(c.text)}</span>
        <button class="btn" data-del="${c.id}">✕</button>
      </div>
    `).join("");
    box.querySelectorAll("[data-cid]").forEach((cb) => {
      cb.onchange = () => {
        const item = n.checklist.find((x) => x.id === cb.dataset.cid);
        if (item) item.isChecked = cb.checked;
        markDirty(n); renderChecklist(); renderNotesList();
      };
    });
    box.querySelectorAll("[data-del]").forEach((b) => {
      b.onclick = () => {
        n.checklist = n.checklist.filter((x) => x.id !== b.dataset.del);
        markDirty(n); renderChecklist(); renderNotesList();
      };
    });
  };

  // --- Meeting Recording + Google Gemini Arabic/English Transcription ---
  const toggleMeetingRecording = async () => {
    const ar = prefs.lang === "ar";
    if (mediaRecorder) { mediaRecorder.stop(); return; }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const mime = MediaRecorder.isTypeSupported("audio/webm;codecs=opus") ? "audio/webm;codecs=opus" : "audio/mp4";
      mediaRecorder = new MediaRecorder(stream, { mimeType: mime });
      recordingChunks = [];
      recordingStartMs = Date.now();
      mediaRecorder.ondataavailable = (e) => { if (e.data.size) recordingChunks.push(e.data); };
      mediaRecorder.onstop = () => {
        const blob = new Blob(recordingChunks, { type: mime });
        const dur = Date.now() - recordingStartMs;
        stream.getTracks().forEach((t) => t.stop());
        clearInterval(recordingTimer);
        mediaRecorder = null;
        $("liveRecBar").style.display = "none";
        applyThemeAndLang();
        const n = activeNote();
        if (n && blob.size > 0) {
          const id = uid();
          sessionAudioBlobs[id] = blob;
          n.audioAttachments = n.audioAttachments || [];
          n.audioAttachments.push({
            id,
            filePath: `meeting_${id}.${mime.includes("webm") ? "webm" : "m4a"}`,
            title: `${ar ? "اجتماع" : "Meeting"} #${n.audioAttachments.length + 1}`,
            durationMs: dur, createdAt: nowMs(), bookmarks: [],
            transcript: "", summary: "", languageHint: prefs.meetingLang || "AUTO"
          });
          markDirty(n);
          toast(ar ? "تم حفظ تسجيل الاجتماع — جاهز للتفريغ عبر Gemini!" : "Meeting saved — ready to transcribe!");
          switchTab("meetings");
          renderRecordings();
        }
      };
      mediaRecorder.start();
      $("liveRecBar").style.display = "flex";
      applyThemeAndLang();
      recordingTimer = setInterval(() => {
        const s = Math.floor((Date.now() - recordingStartMs) / 1000);
        $("liveRecLabel").textContent = `● ${ar ? "جارٍ تسجيل الاجتماع" : "Recording meeting"} ${String(Math.floor(s / 60)).padStart(2, "0")}:${String(s % 60).padStart(2, "0")}`;
      }, 500);
    } catch (err) {
      toast((ar ? "يرجى السماح بصلاحية الميكروفون: " : "Microphone permission denied: ") + err.message);
    }
  };

  const blobToBase64 = (blob) => new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onloadend = () => resolve(String(reader.result).split(",")[1]);
    reader.onerror = reject;
    reader.readAsDataURL(blob);
  });

  const transcribeWithGemini = async (rec, includeSummary) => {
    const ar = prefs.lang === "ar";
    const key = (prefs.geminiApiKey || "").trim();
    if (!key) {
      toast(ar ? "أضف مفتاح Gemini API من الإعدادات أولاً" : "Add your Gemini API Key in Settings first");
      openSettings();
      return;
    }
    const blob = sessionAudioBlobs[rec.id];
    if (!blob) { toast(ar ? "التسجيل الصوتي متاح للتفريغ أثناء الجلسة الحالية." : "Audio blob available during current session."); return; }
    toast(ar ? "جارٍ تحويل الاجتماع لنص عبر Google Gemini..." : "Transcribing meeting with Google Gemini...");
    const langHint = $("meetingLangSelect").value || "AUTO";
    const langLine = langHint === "ARABIC"
      ? "The audio is primarily in Arabic (Egyptian or MSA, possibly mixed with English terms). Transcribe accurately in Arabic."
      : langHint === "ENGLISH"
      ? "The audio is primarily in English. Transcribe accurately in English."
      : "Auto-detect Arabic, English, or mixed Arabic-English speech and preserve each phrase accurately.";
    const prompt = includeSummary
      ? `You are an expert meeting transcriber. ${langLine} Return ONLY valid JSON: {"transcript":"...","summary":"bullet summary","action_items":["task 1"]}`
      : `You are an expert meeting transcriber. ${langLine} Label speakers if distinguishable. Output ONLY the clean transcript text.`;

    try {
      const b64 = await blobToBase64(blob);
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${prefs.geminiModel}:generateContent`;
      const res = await fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": key },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }, { inline_data: { mime_type: blob.type || "audio/webm", data: b64 } }] }],
          generationConfig: Object.assign({ temperature: 0.15 }, includeSummary ? { responseMimeType: "application/json" } : {})
        })
      });
      const json = await res.json();
      if (!res.ok) throw new Error(json?.error?.message || `HTTP ${res.status}`);
      const rawText = json?.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("\n").trim() || "";
      const n = activeNote();
      if (includeSummary) {
        const cleaned = rawText.replace(/^```json/, "").replace(/^```/, "").replace(/```$/, "").trim();
        let parsed = { transcript: rawText, summary: "", action_items: [] };
        try { parsed = JSON.parse(cleaned); } catch {}
        rec.transcript = parsed.transcript || rawText;
        rec.summary = parsed.summary || "";
        if (Array.isArray(parsed.action_items) && parsed.action_items.length) {
          n.checklist = (n.checklist || []).concat(parsed.action_items.map((t) => ({ id: uid(), text: t, isChecked: false, indentLevel: 0 })));
        }
      } else {
        rec.transcript = rawText;
      }
      markDirty(n); renderRecordings(); renderChecklist();
      toast(ar ? "تم التفريغ بنجاح عبر Gemini ✓" : "Transcribed with Gemini ✓");
    } catch (e) {
      toast((ar ? "خطأ Gemini: " : "Gemini error: ") + e.message);
    }
  };

  const renderRecordings = () => {
    const ar = prefs.lang === "ar";
    const box = $("recordingsList");
    const n = activeNote();
    const list = n?.audioAttachments || [];
    if (!list.length) {
      box.innerHTML = `<div class="card" style="text-align:center;color:var(--muted);">${ar ? "لا توجد تسجيلات اجتماعات بعد — اضغط 'بدء التسجيل'" : "No recordings yet — click Start Recording"}</div>`;
      return;
    }
    box.innerHTML = list.map((rec) => {
      const mm = String(Math.floor((rec.durationMs || 0) / 60000)).padStart(2, "0");
      const ss = String(Math.floor(((rec.durationMs || 0) % 60000) / 1000)).padStart(2, "0");
      const audioUrl = sessionAudioBlobs[rec.id] ? URL.createObjectURL(sessionAudioBlobs[rec.id]) : null;
      return `
        <div class="card" style="display:flex;flex-direction:column;gap:8px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <strong>🎙 ${escapeHtml(rec.title)} <small style="color:var(--muted);">(${mm}:${ss})</small></strong>
            <button class="btn danger" data-rdel="${rec.id}">🗑</button>
          </div>
          ${audioUrl ? `<audio controls src="${audioUrl}" style="width:100%;height:34px;"></audio>` : ""}
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button class="btn primary" data-tr="${rec.id}">${ar ? "تفريغ لنص (Gemini)" : "Transcribe (Gemini)"}</button>
            <button class="btn" data-sum="${rec.id}">${ar ? "✨ تفريغ + ملخص + مهام" : "✨ Transcribe + Summary"}</button>
            ${rec.transcript ? `<button class="btn" data-ins="${rec.id}">${ar ? "➕ إدراج في الصفحة" : "➕ Insert into page"}</button>` : ""}
          </div>
          ${rec.summary ? `<div style="background:var(--primary-soft);padding:10px;border-radius:10px;font-size:13px;"><b>${ar ? "الملخص:" : "Summary:"}</b><br/>${escapeHtml(rec.summary).replace(/\n/g, "<br/>")}</div>` : ""}
          ${rec.transcript ? `<div style="background:var(--surface-2);padding:10px;border-radius:10px;font-size:13px;"><b>${ar ? "النص:" : "Transcript:"}</b><br/>${escapeHtml(rec.transcript).replace(/\n/g, "<br/>")}</div>` : ""}
        </div>
      `;
    }).join("");
    box.querySelectorAll("[data-rdel]").forEach((b) => b.onclick = () => {
      n.audioAttachments = n.audioAttachments.filter((x) => x.id !== b.dataset.rdel);
      markDirty(n); renderRecordings();
    });
    box.querySelectorAll("[data-tr]").forEach((b) => b.onclick = () => transcribeWithGemini(n.audioAttachments.find((x) => x.id === b.dataset.tr), false));
    box.querySelectorAll("[data-sum]").forEach((b) => b.onclick = () => transcribeWithGemini(n.audioAttachments.find((x) => x.id === b.dataset.sum), true));
    box.querySelectorAll("[data-ins]").forEach((b) => b.onclick = () => {
      const rec = n.audioAttachments.find((x) => x.id === b.dataset.ins);
      const block = (rec.summary ? `## ${rec.title} — Summary\n${rec.summary}\n\n` : "") + `## ${rec.title}\n${rec.transcript}`;
      n.bodyText = n.bodyText ? n.bodyText + "\n\n" + block : block;
      markDirty(n); switchTab("page"); renderEditor();
    });
  };

  // --- Google Drive Sync (EXACT same folder & JSON schema as Android!) ---
  const connectDrive = () => {
    const clientId = (prefs.driveClientId || "").trim();
    if (!clientId) {
      toast(prefs.lang === "ar" ? "أدخل Google Web OAuth Client ID أولاً" : "Enter a Google Web OAuth Client ID first");
      return;
    }
    if (!window.google?.accounts?.oauth2) { toast("Google Identity Services not loaded yet"); return; }
    const tokenClient = google.accounts.oauth2.initTokenClient({
      client_id: clientId,
      scope: "https://www.googleapis.com/auth/drive.file email",
      callback: async (resp) => {
        if (resp.access_token) {
          driveAccessToken = resp.access_token;
          prefs.driveEmail = "Google Drive ✓";
          savePrefs(); applyThemeAndLang(); await syncWithDrive();
        }
      }
    });
    tokenClient.requestAccessToken({ prompt: "consent" });
  };

  const driveReq = async (url, opts = {}) => {
    const r = await fetch(url, Object.assign({}, opts, {
      headers: Object.assign({ Authorization: `Bearer ${driveAccessToken}` }, opts.headers || {})
    }));
    if (!r.ok) throw new Error(`Drive HTTP ${r.status}`);
    return r;
  };

  const ensureDriveFolder = async () => {
    const q = encodeURIComponent(`name = '${SYNC_FOLDER_NAME}' and mimeType = 'application/vnd.google-apps.folder' and trashed = false`);
    const list = await (await driveReq(`https://www.googleapis.com/drive/v3/files?q=${q}&fields=files(id,name)`)).json();
    if (list.files?.length) return list.files[0].id;
    const created = await (await driveReq("https://www.googleapis.com/drive/v3/files", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: SYNC_FOLDER_NAME, mimeType: "application/vnd.google-apps.folder" })
    })).json();
    return created.id;
  };

  const uploadJsonMultipart = async (folderId, name, dataObj, existingId) => {
    const boundary = "qalam_boundary_" + Date.now();
    const meta = { name, mimeType: "application/json" };
    if (!existingId) meta.parents = [folderId];
    const body = `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify(meta)}\r\n--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify(dataObj)}\r\n--${boundary}--`;
    const url = existingId
      ? `https://www.googleapis.com/upload/drive/v3/files/${existingId}?uploadType=multipart&fields=id`
      : "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id";
    return (await (await driveReq(url, {
      method: existingId ? "PATCH" : "POST",
      headers: { "Content-Type": `multipart/related; boundary=${boundary}` },
      body
    })).json()).id;
  };

  const syncWithDrive = async () => {
    const ar = prefs.lang === "ar";
    if (!driveAccessToken) { connectDrive(); return; }
    try {
      toast(ar ? "جارٍ المزامنة مع Google Drive..." : "Syncing with Google Drive...");
      const folderId = await ensureDriveFolder();
      const q = encodeURIComponent(`'${folderId}' in parents and trashed = false`);
      const remote = (await (await driveReq(`https://www.googleapis.com/drive/v3/files?q=${q}&pageSize=500&fields=files(id,name,modifiedTime)`)).json()).files || [];
      const byName = Object.fromEntries(remote.map((f) => [f.name, f]));

      if (byName[FOLDERS_FILE]) {
        const rf = await (await driveReq(`https://www.googleapis.com/drive/v3/files/${byName[FOLDERS_FILE].id}?alt=media`)).json();
        if (Array.isArray(rf)) {
          rf.forEach((f) => {
            const local = state.folders.find((x) => x.id === f.id);
            if (!local || f.updatedAt >= local.updatedAt) state.folders = state.folders.filter((x) => x.id !== f.id).concat(f);
          });
        }
      }
      await uploadJsonMultipart(folderId, FOLDERS_FILE, state.folders, byName[FOLDERS_FILE]?.id);

      let pulled = 0, pushed = 0;
      for (const fm of remote.filter((f) => f.name.startsWith("note_") && f.name.endsWith(".json"))) {
        const bundle = await (await driveReq(`https://www.googleapis.com/drive/v3/files/${fm.id}?alt=media`)).json();
        const local = state.notes.find((x) => x.id === bundle.id);
        if (!local || bundle.updatedAt > local.updatedAt) {
          state.notes = state.notes.filter((x) => x.id !== bundle.id).concat(Object.assign({}, bundle, { driveFileId: fm.id, isDirty: false }));
          pulled++;
        }
      }
      for (const n of state.notes.filter((x) => x.isDirty)) {
        const fileName = `note_${n.id}.json`;
        const id = await uploadJsonMultipart(folderId, fileName, n, n.driveFileId || byName[fileName]?.id);
        n.driveFileId = id; n.isDirty = false; pushed++;
      }
      saveState(); renderAll();
      toast(`Synced OK • ↑${pushed} ↓${pulled}`);
    } catch (e) { toast("Sync error: " + e.message); }
  };

  const switchTab = (tab) => {
    activeTab = tab;
    document.querySelectorAll(".tab-btn").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
    $("viewPage").style.display = tab === "page" ? "flex" : "none";
    $("viewChecklist").style.display = tab === "checklist" ? "flex" : "none";
    $("viewMeetings").style.display = tab === "meetings" ? "flex" : "none";
    if (tab === "page") setTimeout(redrawAllCanvases, 30);
  };

  const openSettings = () => {
    $("geminiKeyInput").value = prefs.geminiApiKey || "";
    $("geminiModelSelect").value = prefs.geminiModel || "gemini-2.5-flash";
    $("driveClientIdInput").value = prefs.driveClientId || "";
    $("settingsModal").classList.add("open");
  };

  const escapeHtml = (s) => String(s || "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const renderAll = () => { applyThemeAndLang(); renderSidebar(); renderNotesList(); renderOpenTabsBar(); renderEditor(); };

  // --- Wire UI events ---
  $("newNoteBtn").onclick = () => {
    const n = {
      id: uid(), title: "", bodyText: "", checklist: [],
      folderId: filter.mode === "FOLDER" ? filter.folderId : null, tagNames: [],
      isPinned: false, isFavorite: false, isLocked: false, isArchived: false, isDeleted: false,
      pageTemplate: "LINED", paperColorHex: "#FFFFFF", pageCount: 1, ocrText: "",
      audioAttachments: [], imageAttachments: [], strokes: [],
      createdAt: nowMs(), updatedAt: nowMs(), syncVersion: 1, deviceId: prefs.deviceId,
      isDirty: true, driveFileId: null
    };
    state.notes.unshift(n); saveState(); switchTab("page"); openNoteInTab(n.id);
  };
  $("addPageTopBtn").onclick = () => appendNewPage(true);
  $("searchInput").oninput = renderNotesList;
  $("noteTitle").oninput = (e) => { const n = activeNote(); if (n) { n.title = e.target.value; markDirty(n); renderNotesList(); renderOpenTabsBar(); } };
  $("templateSelect").onchange = (e) => { const n = activeNote(); if (n) { n.pageTemplate = e.target.value; markDirty(n); renderEditor(); } };
  $("paperColorPicker").oninput = (e) => { const n = activeNote(); if (n) { n.paperColorHex = e.target.value; markDirty(n); renderEditor(); } };
  $("pinBtn").onclick = () => { const n = activeNote(); if (n) { n.isPinned = !n.isPinned; markDirty(n); renderAll(); } };
  $("favBtn").onclick = () => { const n = activeNote(); if (n) { n.isFavorite = !n.isFavorite; markDirty(n); renderAll(); } };
  $("trashBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    n.isDeleted = !n.isDeleted; markDirty(n); activeNoteId = filteredNotes()[0]?.id || null; renderAll();
  };
  $("syncBtn").onclick = syncWithDrive;

  document.querySelectorAll(".tab-btn").forEach((b) => b.onclick = () => switchTab(b.dataset.tab));
  $("modeTextBtn").onclick = () => {
    inputMode = "TEXT";
    $("modeTextBtn").classList.add("active"); $("modePenBtn").classList.remove("active");
    $("penToolsRow").style.display = "none";
    redrawAllCanvases();
  };
  $("modePenBtn").onclick = () => {
    inputMode = "PEN";
    $("modePenBtn").classList.add("active"); $("modeTextBtn").classList.remove("active");
    $("penToolsRow").style.display = "flex";
    redrawAllCanvases();
  };
  $("penToolSelect").onchange = (e) => activePenTool = e.target.value;
  $("penWidth").oninput = (e) => activePenWidth = Number(e.target.value);
  $("undoStrokeBtn").onclick = () => {
    const n = activeNote(); if (!n || !strokeUndoStack.length) return;
    n.strokes = JSON.parse(strokeUndoStack.pop());
    markDirty(n); redrawAllCanvases();
  };
  $("clearStrokesBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    strokeUndoStack.push(JSON.stringify(n.strokes || []));
    n.strokes = []; markDirty(n); redrawAllCanvases();
  };
  $("swatchRow").innerHTML = INK_COLORS.map((c, i) => `<div class="swatch ${i === 0 ? "active" : ""}" style="background:${c};" data-c="${c}"></div>`).join("");
  $("swatchRow").querySelectorAll(".swatch").forEach((el) => el.onclick = () => {
    activeInkColor = el.dataset.c;
    $("swatchRow").querySelectorAll(".swatch").forEach((s) => s.classList.remove("active"));
    el.classList.add("active");
  });

  $("addTaskBtn").onclick = () => {
    const n = activeNote(); const val = $("newTaskInput").value.trim();
    if (!n || !val) return;
    n.checklist = n.checklist || [];
    n.checklist.push({ id: uid(), text: val, isChecked: false, indentLevel: 0 });
    $("newTaskInput").value = ""; markDirty(n); renderChecklist(); renderNotesList();
  };
  $("newTaskInput").onkeydown = (e) => { if (e.key === "Enter") $("addTaskBtn").click(); };

  $("recordMeetingBtn").onclick = toggleMeetingRecording;
  $("recInTabBtn").onclick = toggleMeetingRecording;
  $("stopRecTopBtn").onclick = () => { if (mediaRecorder) mediaRecorder.stop(); };

  $("closeSettingsBtn").onclick = () => $("settingsModal").classList.remove("open");
  $("langArBtn").onclick = () => { prefs.lang = "ar"; savePrefs(); renderAll(); };
  $("langEnBtn").onclick = () => { prefs.lang = "en"; savePrefs(); renderAll(); };
  $("themeLightBtn").onclick = () => { prefs.theme = "light"; savePrefs(); applyThemeAndLang(); };
  $("themeDarkBtn").onclick = () => { prefs.theme = "dark"; savePrefs(); applyThemeAndLang(); };
  $("geminiKeyInput").oninput = (e) => { prefs.geminiApiKey = e.target.value.trim(); savePrefs(); };
  $("geminiModelSelect").onchange = (e) => { prefs.geminiModel = e.target.value; savePrefs(); };
  $("meetingLangSelect").onchange = (e) => { prefs.meetingLang = e.target.value; savePrefs(); };
  $("driveClientIdInput").oninput = (e) => { prefs.driveClientId = e.target.value.trim(); savePrefs(); };
  $("driveConnectBtn").onclick = connectDrive;
  $("driveSyncNowBtn").onclick = syncWithDrive;

  $("exportJsonBtn").onclick = () => {
    const manifest = { version: 1, exportedAt: nowMs(), deviceId: prefs.deviceId, folders: state.folders, notes: state.notes };
    const blob = new Blob([JSON.stringify(manifest, null, 2)], { type: "application/json" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob); a.download = `QalamNotes_Backup_${Date.now()}.json`; a.click();
  };
  $("importJsonInput").onchange = async (e) => {
    const f = e.target.files?.[0]; if (!f) return;
    try {
      const m = JSON.parse(await f.text());
      if (Array.isArray(m.folders)) m.folders.forEach((rf) => { state.folders = state.folders.filter((x) => x.id !== rf.id).concat(rf); });
      if (Array.isArray(m.notes)) {
        m.notes.forEach((rn) => { state.notes = state.notes.filter((x) => x.id !== rn.id).concat(rn); });
        activeNoteId = state.notes[0]?.id || activeNoteId;
      }
      saveState(); renderAll();
      toast(prefs.lang === "ar" ? "تم استيراد النسخة بنجاح ✓" : "Backup imported ✓");
    } catch (err) { toast("Import error: " + err.message); }
  };

  window.addEventListener("resize", () => { if (activeTab === "page") redrawAllCanvases(); });
  if ("serviceWorker" in navigator) navigator.serviceWorker.register("./sw.js").catch(() => {});

  initScrollAutoPagination();
  renderAll();
})();
