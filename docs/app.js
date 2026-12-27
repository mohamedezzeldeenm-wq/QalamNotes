/* QalamNotes Desktop / MacBook / Windows Companion App (v1.5.0)
 * Pinch-to-zoom + stacked pages + unified text & stylus ink + Gemini meetings (IndexedDB audio)
 * + .qnote / Word .docx / PDF / Plain Text export + .pptx import + Live Collab + Google Drive sync.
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
        bodyText: "هذه النسخة تعمل على MacBook و Windows و Linux وتستخدم نفس صيغة بيانات تطبيق أندرويد (Google Drive QalamNotes_Sync).\n\n• صفحات متتابعة رأسياً تحت بعضها: اسحب لفوق أو اكتب لآخر الصفحة وتظهر الصفحة التالية أوتوماتيك!\n• زووم بإصبعين (أو Trackpad pinch / Ctrl + Scroll) داخل النوت نفسها تماماً مثل Samsung Notes!\n• اكتب نصاً وبالقلم على نفس الصفحة الواحدة (⌨ نص / ✒ قلم)\n• صدّر مشاركاتك بصيغة .qnote أو Word (.docx) أو PDF أو نص عادي، واستورد PowerPoint (.pptx)\n• سجّل اجتماعاتك وحوّلها لنص وملخص ومهام عبر Google Gemini (عربي وإنجليزي)\n• شارك الملاحظة لايف مع أصدقائك عبر إيميل Google Drive!",
        checklist: [
          { id: uid(), text: "إضافة واختبار مفتاح Google Gemini API من أيقونة ✦ Gemini", isChecked: false, indentLevel: 0 },
          { id: uid(), text: "تجربة الزووم والسحب لتظهر الصفحة التالية تلقائياً", isChecked: false, indentLevel: 0 }
        ],
        folderId: "f-work",
        tagNames: ["دليل"],
        collaborators: [],
        isSharedLive: false,
        lastEditedBy: "",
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
  let audioUrlCache = {};
  let autoAppendGuardCount = 0;
  let livePollTimer = null;
  let noteZoom = 1;

  // --- IndexedDB persistent audio storage so recordings survive reloads on Windows & MacBook ---
  const openAudioDb = () => new Promise((resolve, reject) => {
    const req = indexedDB.open("qalamnotes_audio_v1", 1);
    req.onupgradeneeded = () => req.result.createObjectStore("blobs");
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
  const saveAudioBlob = async (id, blob) => {
    sessionAudioBlobs[id] = blob;
    try {
      const db = await openAudioDb();
      const tx = db.transaction("blobs", "readwrite");
      tx.objectStore("blobs").put(blob, id);
    } catch {}
  };
  const loadAudioBlob = async (id) => {
    if (sessionAudioBlobs[id]) return sessionAudioBlobs[id];
    try {
      const db = await openAudioDb();
      return await new Promise((resolve) => {
        const tx = db.transaction("blobs", "readonly");
        const r = tx.objectStore("blobs").get(id);
        r.onsuccess = () => {
          if (r.result) sessionAudioBlobs[id] = r.result;
          resolve(r.result || null);
        };
        r.onerror = () => resolve(null);
      });
    } catch { return null; }
  };
  const normalizeAudioMime = (mimeOrName) => {
    const clean = String(mimeOrName || "").split(";")[0].trim().toLowerCase();
    if (clean.startsWith("audio/")) {
      if (clean === "audio/x-m4a" || clean === "audio/mp4a-latm") return "audio/m4a";
      if (clean === "audio/x-wav") return "audio/wav";
      if (clean === "audio/x-aac") return "audio/aac";
      if (clean === "audio/mpeg") return "audio/mp3";
      return clean;
    }
    if (clean.endsWith(".m4a")) return "audio/m4a";
    if (clean.endsWith(".mp3")) return "audio/mp3";
    if (clean.endsWith(".wav")) return "audio/wav";
    if (clean.endsWith(".ogg")) return "audio/ogg";
    if (clean.endsWith(".aac")) return "audio/aac";
    if (clean.endsWith(".webm")) return "audio/webm";
    return "audio/webm";
  };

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

  let isReadingMode = false;
  let penLockedStylusOnly = false;
  let textUndoStack = [];
  let textRedoStack = [];
  let activeSubStrip = null;

  const ensureFormat = (n) => {
    n.formatState = Object.assign({
      isBold: false, isItalic: false, isUnderline: false, isStrikethrough: false,
      fontSizeSp: 15, textColorHex: null, highlightHex: null,
      alignCenter: false, alignEnd: false, indentLevel: 0
    }, n.formatState || {});
    return n.formatState;
  };

  const applyThemeAndLang = () => {
    document.documentElement.dataset.theme = prefs.theme;
    document.documentElement.lang = prefs.lang;
    document.documentElement.dir = prefs.lang === "ar" ? "rtl" : "ltr";
    const ar = prefs.lang === "ar";
    if ($("brandTitle")) $("brandTitle").textContent = ar ? "قلم نوتس" : "QalamNotes";
    if ($("accountBadge")) $("accountBadge").textContent = prefs.driveEmail || (ar ? "محفوظ محلياً" : "Saved locally");
    if ($("newNoteBtn")) $("newNoteBtn").textContent = ar ? "+ جديد" : "+ New";
    if ($("addPageTopBtn")) $("addPageTopBtn").textContent = ar ? "📄 إضافة صفحة جديدة" : "📄 Add new page";
    if ($("searchInput")) $("searchInput").placeholder = ar ? "ابحث في الملاحظات والوسوم..." : "Search notes & tags...";
    if ($("noteTitle")) $("noteTitle").placeholder = ar ? "Title / العنوان" : "Title";
    if ($("settingsTitle")) $("settingsTitle").textContent = ar ? "الإعدادات والمزامنة" : "Settings & Sync";
    if ($("liveShareBtn")) $("liveShareBtn").textContent = ar ? "👥 مشاركة لايف (.qnote Live)" : "👥 Live Share (.qnote)";
    if ($("shareExportBtn")) $("shareExportBtn").textContent = ar ? "↗ مشاركة / تصدير (.qnote / Word / PDF)" : "↗ Share / Export (.qnote / Word / PDF)";
    if ($("syncBtn")) $("syncBtn").textContent = ar ? "☁️ مزامنة Google Drive" : "☁️ Sync Google Drive";
    if ($("recordMeetingBtn")) $("recordMeetingBtn").title = mediaRecorder ? (ar ? "إيقاف التسجيل" : "Stop recording") : (ar ? "تسجيل اجتماع" : "Record meeting");
    if ($("geminiBannerBtn")) {
      const ready = Boolean((prefs.geminiApiKey || "").trim());
      $("geminiBannerBtn").textContent = ready
        ? (ar ? `✦ Gemini جاهز (${prefs.geminiModel || "gemini-2.5-flash"}) — اضغط للتعديل أو الاختبار` : `✦ Gemini ready (${prefs.geminiModel || "gemini-2.5-flash"}) — click to edit or test`)
        : (ar ? "✦ اضغط هنا لإضافة أو اختبار مفتاح Google Gemini API لتفريغ الاجتماعات" : "✦ Click here to add or test your Google Gemini API key for transcription");
      $("geminiBannerBtn").style.color = ready ? "#059669" : "#4285F4";
    }
    const n = activeNote();
    if ($("liveStatusPill")) {
      const isLive = n && (n.isSharedLive || (n.collaborators || []).length > 0);
      $("liveStatusPill").textContent = isLive ? (ar ? "● لايف" : "● Live") : "";
    }
    if ($("zoomResetBtn")) $("zoomResetBtn").textContent = `${Math.round(noteZoom * 100)}%`;
    if ($("readingModeBtn")) {
      $("readingModeBtn").classList.toggle("active", isReadingMode);
      $("readingModeBtn").textContent = isReadingMode ? "✏️" : "📖";
    }
    if ($("samsungBottomBar")) $("samsungBottomBar").style.display = isReadingMode ? "none" : "flex";
    if ($("modeSwitchCircleBtn")) $("modeSwitchCircleBtn").textContent = inputMode === "TEXT" ? "〰" : "⌨";
    if ($("textToolRow")) $("textToolRow").style.display = inputMode === "TEXT" ? "flex" : "none";
    if ($("penToolRow")) $("penToolRow").style.display = inputMode === "PEN" ? "flex" : "none";
    if ($("penLockBtn")) $("penLockBtn").textContent = penLockedStylusOnly ? "🔒" : "🔓";
    if ($("openTabsBar")) $("openTabsBar").style.display = openTabIds.length > 1 ? "flex" : "none";
    if ($("subTabsRow")) $("subTabsRow").style.display = activeTab === "page" ? "none" : "flex";
    if (n && $("fontSizeSelect")) {
      const f = ensureFormat(n);
      $("fontSizeSelect").value = String(f.fontSizeSp || 15);
      if ($("txtBoldBtn")) $("txtBoldBtn").classList.toggle("active", !!f.isBold);
      if ($("txtItalicBtn")) $("txtItalicBtn").classList.toggle("active", !!f.isItalic);
      if ($("txtUnderlineBtn")) $("txtUnderlineBtn").classList.toggle("active", !!f.isUnderline);
      if ($("txtStrikeBtn")) $("txtStrikeBtn").classList.toggle("active", !!f.isStrikethrough);
      if ($("txtAlignBtn")) $("txtAlignBtn").classList.toggle("active", !!(f.alignCenter || f.alignEnd));
      if ($("txtIndentBtn")) $("txtIndentBtn").classList.toggle("active", (f.indentLevel || 0) > 0);
    }
  };

  const setNoteZoom = (z) => {
    noteZoom = Math.max(0.5, Math.min(3.5, Math.round(z * 20) / 20));
    const stack = $("pagesStack");
    if (stack) {
      stack.style.transform = noteZoom === 1 ? "none" : `scale(${noteZoom})`;
      stack.style.transformOrigin = "top center";
      // Keep bottom scrollable room when zoomed in
      const extraH = noteZoom > 1 ? Math.round(stack.scrollHeight * (noteZoom - 1) * 0.45) : 0;
      stack.style.marginBottom = extraH > 0 ? `${extraH}px` : "0px";
    }
    if ($("zoomResetBtn")) $("zoomResetBtn").textContent = `${Math.round(noteZoom * 100)}%`;
  };

  const initPinchAndZoom = () => {
    const stage = $("unifiedStage");
    if (!stage) return;
    // MacBook trackpad pinch & Windows Ctrl+Scroll wheel zoom
    stage.addEventListener("wheel", (e) => {
      if (e.ctrlKey || e.metaKey) {
        e.preventDefault();
        const delta = e.deltaY < 0 ? 0.12 : -0.12;
        setNoteZoom(noteZoom + delta);
      }
    }, { passive: false });

    // Touch screen 2-finger pinch-to-zoom (Samsung Notes-style!)
    let pinchStartDist = 0;
    let pinchStartZoom = 1;
    stage.addEventListener("touchstart", (e) => {
      if (e.touches.length === 2) {
        pinchStartDist = Math.hypot(
          e.touches[0].clientX - e.touches[1].clientX,
          e.touches[0].clientY - e.touches[1].clientY
        );
        pinchStartZoom = noteZoom;
      }
    }, { passive: true });
    stage.addEventListener("touchmove", (e) => {
      if (e.touches.length === 2 && pinchStartDist > 0) {
        e.preventDefault();
        const dist = Math.hypot(
          e.touches[0].clientX - e.touches[1].clientX,
          e.touches[0].clientY - e.touches[1].clientY
        );
        setNoteZoom(pinchStartZoom * (dist / pinchStartDist));
      }
    }, { passive: false });
    stage.addEventListener("touchend", (e) => {
      if (e.touches.length < 2) pinchStartDist = 0;
    }, { passive: true });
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
    const fmt = ensureFormat(n);
    const templateClass = n.pageTemplate === "GRID" ? "paper-grid"
      : n.pageTemplate === "DOTTED" ? "paper-dotted"
      : n.pageTemplate === "BLANK" ? "" : "paper-lined";
    const rawBg = n.paperColorHex || "#FFFFFF";
    const bgHex = (prefs.theme === "dark" && rawBg.toUpperCase() === "#FFFFFF") ? "#000000" : rawBg;
    const hex = bgHex.replace("#", "");
    const lum = (0.299 * (parseInt(hex.slice(0, 2), 16) || 255) +
      0.587 * (parseInt(hex.slice(2, 4), 16) || 255) +
      0.114 * (parseInt(hex.slice(4, 6), 16) || 255)) / 255;
    const defaultInk = lum < 0.4 ? "#F1F5F9" : "#0F172A";
    const badgeColor = lum < 0.4 ? "rgba(255,255,255,0.42)" : "rgba(100,116,139,0.72)";

    stack.innerHTML = "";

    for (let p = 0; p < total; p++) {
      const sheet = document.createElement("div");
      sheet.className = `page-sheet ${templateClass}`;
      sheet.dataset.pageIndex = String(p);
      sheet.style.backgroundColor = bgHex;
      sheet.style.borderRadius = "2px";

      const pdfBgUrl = (n.pdfPageImages && n.pdfPageImages[p]) || null;
      if (pdfBgUrl) {
        sheet.style.backgroundColor = "#FFFFFF";
        sheet.style.backgroundImage = `url("${pdfBgUrl}")`;
        sheet.style.backgroundSize = "contain";
        sheet.style.backgroundRepeat = "no-repeat";
        sheet.style.backgroundPosition = "center top";
        sheet.classList.remove("paper-lined", "paper-grid", "paper-dotted");
      }

      if (p === 0) {
        const ta = document.createElement("textarea");
        ta.className = "text-layer";
        ta.id = "noteBody";
        ta.readOnly = isReadingMode;
        ta.placeholder = isReadingMode || pdfBgUrl ? "" : (ar ? "اكتب هنا أو اضغط 〰 للكتابة بالقلم..." : "Type here or tap 〰 for Pen mode...");
        ta.value = n.bodyText || "";
        ta.style.color = pdfBgUrl && !fmt.textColorHex ? "#0F172A" : (fmt.textColorHex || defaultInk);
        ta.style.backgroundColor = fmt.highlightHex || "transparent";
        ta.style.fontSize = `${fmt.fontSizeSp || 15}px`;
        ta.style.fontWeight = fmt.isBold ? "700" : "400";
        ta.style.fontStyle = fmt.isItalic ? "italic" : "normal";
        const decos = [];
        if (fmt.isUnderline) decos.push("underline");
        if (fmt.isStrikethrough) decos.push("line-through");
        ta.style.textDecoration = decos.join(" ") || "none";
        ta.style.textAlign = fmt.alignCenter ? "center" : (fmt.alignEnd ? (ar ? "left" : "right") : "start");
        ta.style.paddingInlineStart = `${32 + (fmt.indentLevel || 0) * 24}px`;
        ta.oninput = (e) => {
          textUndoStack.push(n.bodyText || "");
          if (textUndoStack.length > 50) textUndoStack.shift();
          textRedoStack = [];
          n.bodyText = e.target.value;
          markDirty(n);
          const extra = Math.max(760, e.target.scrollHeight + 80);
          sheet.style.minHeight = extra + "px";
          redrawPageCanvas(canvas, p, n);
        };
        sheet.appendChild(ta);
      }

      // Free-floating draggable & resizable images on their page
      (n.imageAttachments || []).filter((img) => (img.pageIndex || 0) === p).forEach((img) => {
        const wrap = document.createElement("div");
        wrap.className = "floating-img";
        const x = img.posX ?? 30;
        const y = img.posY ?? 140;
        const w = img.widthDp ?? 220;
        const h = img.heightDp ?? 170;
        wrap.style.left = x + "px";
        wrap.style.top = y + "px";
        wrap.style.width = w + "px";
        wrap.style.height = h + "px";
        wrap.style.pointerEvents = (!isReadingMode && inputMode === "TEXT") ? "auto" : "none";

        const el = document.createElement("img");
        el.src = img.dataUrl || img.filePath;
        wrap.appendChild(el);

        const delBtn = document.createElement("button");
        delBtn.type = "button";
        delBtn.className = "img-del-btn";
        delBtn.textContent = "×";
        delBtn.onclick = (ev) => {
          ev.stopPropagation();
          n.imageAttachments = (n.imageAttachments || []).filter((x) => x.id !== img.id);
          markDirty(n); renderStackedPages();
        };
        wrap.appendChild(delBtn);

        const handle = document.createElement("div");
        handle.className = "img-resize-handle";
        wrap.appendChild(handle);

        // Drag to move anywhere on page
        wrap.addEventListener("pointerdown", (ev) => {
          if (ev.target === handle || ev.target === delBtn || isReadingMode || inputMode !== "TEXT") return;
          ev.preventDefault(); ev.stopPropagation();
          wrap.classList.add("selected");
          const sx = ev.clientX, sy = ev.clientY;
          const ox = img.posX ?? 30, oy = img.posY ?? 140;
          const scale = noteZoom || 1;
          const move = (m) => {
            img.posX = Math.max(0, ox + (m.clientX - sx) / scale);
            img.posY = Math.max(0, oy + (m.clientY - sy) / scale);
            wrap.style.left = img.posX + "px";
            wrap.style.top = img.posY + "px";
          };
          const up = () => {
            window.removeEventListener("pointermove", move);
            window.removeEventListener("pointerup", up);
            markDirty(n);
          };
          window.addEventListener("pointermove", move);
          window.addEventListener("pointerup", up);
        });

        // Corner handle to resize
        handle.addEventListener("pointerdown", (ev) => {
          ev.preventDefault(); ev.stopPropagation();
          const sx = ev.clientX, sy = ev.clientY;
          const ow = img.widthDp ?? 220, oh = img.heightDp ?? 170;
          const scale = noteZoom || 1;
          const move = (m) => {
            img.widthDp = Math.max(64, Math.min(720, ow + (m.clientX - sx) / scale));
            img.heightDp = Math.max(64, Math.min(720, oh + (m.clientY - sy) / scale));
            wrap.style.width = img.widthDp + "px";
            wrap.style.height = img.heightDp + "px";
          };
          const up = () => {
            window.removeEventListener("pointermove", move);
            window.removeEventListener("pointerup", up);
            markDirty(n);
          };
          window.addEventListener("pointermove", move);
          window.addEventListener("pointerup", up);
        });

        sheet.appendChild(wrap);
      });

      const canvas = document.createElement("canvas");
      canvas.className = `ink-canvas ${!isReadingMode && inputMode === "PEN" ? "drawing" : "pass-through"}`;
      canvas.dataset.pageIndex = String(p);
      bindCanvasEvents(canvas, p);
      sheet.appendChild(canvas);

      const badge = document.createElement("div");
      badge.className = "page-badge";
      badge.style.cssText = `background:transparent;color:${badgeColor};font-size:11px;padding:2px 8px;`;
      badge.textContent = `${p + 1}/${total}`;
      sheet.appendChild(badge);

      stack.appendChild(sheet);
      setTimeout(() => redrawPageCanvas(canvas, p, n), 0);
    }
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
      const scale = noteZoom || 1;
      return {
        x: (e.clientX - rect.left) / scale,
        y: (e.clientY - rect.top) / scale,
        pressure: e.pressure || 0.5,
        tilt: 0,
        t: Date.now()
      };
    };
    canvas.addEventListener("pointerdown", (e) => {
      if (isReadingMode) return;
      const isPen = e.pointerType === "pen";
      if (inputMode !== "PEN" && !isPen) return;
      if (penLockedStylusOnly && !isPen) return;
      // Only ignore secondary non-pen pointers (so resting palm + pen draws smoothly!)
      if (!isPen && !e.isPrimary) { drawing = false; pts = []; return; }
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

  // True Samsung Notes Pull-Up-to-Add-Page gesture (wheel overscroll OR touch pull-up — works even on blank 1/1!)
  const initScrollAutoPagination = () => {
    const stage = $("unifiedStage");
    const pill = $("pullAddPill");
    if (!stage) return;
    let pullAccum = 0;
    let resetTimer = null;
    const threshold = 95;

    const showPull = (px) => {
      if (!pill || isReadingMode || activeTab !== "page") return;
      const ar = prefs.lang === "ar";
      const n = activeNote();
      const nextNum = n ? ensurePageCount(n) + 1 : 2;
      if (px > 10) {
        pill.classList.add("show");
        const ready = px >= threshold;
        pill.classList.toggle("ready", ready);
        pill.textContent = ready
          ? (ar ? `✓ تم إضافة صفحة ${nextNum}` : `✓ Adding page ${nextNum}`)
          : (ar ? `↑ ارفع الصفحة لفوق لإضافة صفحة ${nextNum}` : `↑ Pull up to add page ${nextNum}`);
      } else {
        pill.classList.remove("show", "ready");
      }
    };

    stage.addEventListener("scroll", () => {
      updatePageIndicator();
    }, { passive: true });

    // MacBook trackpad / Windows mouse wheel overscroll down at bottom of last page
    stage.addEventListener("wheel", (e) => {
      if (e.ctrlKey || e.metaKey || activeTab !== "page" || isReadingMode) return;
      const atBottom = stage.scrollTop + stage.clientHeight >= stage.scrollHeight - 4;
      if (atBottom && e.deltaY > 0) {
        pullAccum += e.deltaY;
        showPull(pullAccum);
        clearTimeout(resetTimer);
        if (pullAccum >= threshold) {
          pullAccum = 0;
          appendNewPage(true);
          setTimeout(() => showPull(0), 650);
        } else {
          resetTimer = setTimeout(() => { pullAccum = 0; showPull(0); }, 450);
        }
      } else {
        pullAccum = 0;
        showPull(0);
      }
    }, { passive: true });

    // Touch screen pull-up at bottom edge of last page
    let touchStartY = 0;
    let touchPull = 0;
    stage.addEventListener("touchstart", (e) => {
      if (e.touches.length === 1) touchStartY = e.touches[0].clientY;
    }, { passive: true });
    stage.addEventListener("touchmove", (e) => {
      if (e.touches.length !== 1 || activeTab !== "page" || isReadingMode) return;
      const atBottom = stage.scrollTop + stage.clientHeight >= stage.scrollHeight - 4;
      const dy = touchStartY - e.touches[0].clientY;
      if (atBottom && dy > 0) {
        touchPull = dy;
        showPull(touchPull);
      }
    }, { passive: true });
    stage.addEventListener("touchend", () => {
      if (touchPull >= threshold) {
        appendNewPage(true);
      }
      touchPull = 0;
      setTimeout(() => showPull(0), 250);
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
          saveAudioBlob(id, blob);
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
    const blob = await loadAudioBlob(rec.id);
    if (!blob) {
      toast(ar ? "ملف الصوت غير موجود — استورده مرة أخرى أو سجّل اجتماعاً جديداً." : "Audio blob missing — import or record again.");
      return;
    }
    const mimeType = normalizeAudioMime(blob.type || rec.filePath);
    toast(ar ? `جارٍ تفريغ الاجتماع (${mimeType}) عبر Google Gemini...` : `Transcribing (${mimeType}) with Gemini...`);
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
      const models = Array.from(new Set([prefs.geminiModel || "gemini-2.5-flash", "gemini-2.5-flash", "gemini-2.0-flash"]));
      let rawText = "";
      let lastErr = "Gemini request failed";
      let usedModel = models[0];
      let succeeded = false;

      for (const model of models) {
        const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
        const res = await fetch(url, {
          method: "POST",
          headers: { "Content-Type": "application/json", "x-goog-api-key": key },
          body: JSON.stringify({
            contents: [{ parts: [{ text: prompt }, { inline_data: { mime_type: mimeType, data: b64 } }] }],
            generationConfig: Object.assign({ temperature: 0.15 }, includeSummary ? { responseMimeType: "application/json" } : {})
          })
        });
        const json = await res.json();
        if (res.ok) {
          rawText = json?.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("\n").trim() || "";
          usedModel = model;
          succeeded = true;
          break;
        }
        lastErr = json?.error?.message || `HTTP ${res.status}`;
        if (res.status !== 404) break;
      }
      if (!succeeded) throw new Error(lastErr);
      if (!rawText) throw new Error(ar ? "لم يُرجع Gemini نصاً واضحاً من التسجيل" : "Gemini returned empty transcript");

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
      toast(ar ? `تم التفريغ بنجاح (${usedModel}) ✓` : `Transcribed with ${usedModel} ✓`);
    } catch (e) {
      toast((ar ? "خطأ Gemini: " : "Gemini error: ") + e.message);
    }
  };

  const renderRecordings = async () => {
    const ar = prefs.lang === "ar";
    const box = $("recordingsList");
    const n = activeNote();
    const list = n?.audioAttachments || [];
    if (!list.length) {
      box.innerHTML = `<div class="card" style="text-align:center;color:var(--muted);">${ar ? "لا توجد تسجيلات اجتماعات بعد — اضغط 'بدء التسجيل' أو 'استيراد صوت'" : "No recordings yet — click Start Recording or Import Audio"}</div>`;
      return;
    }
    // Warm audio URLs from IndexedDB so players survive page reloads
    await Promise.all(list.map(async (rec) => {
      if (!audioUrlCache[rec.id]) {
        const blob = await loadAudioBlob(rec.id);
        if (blob) audioUrlCache[rec.id] = URL.createObjectURL(blob);
      }
    }));
    box.innerHTML = list.map((rec) => {
      const mm = String(Math.floor((rec.durationMs || 0) / 60000)).padStart(2, "0");
      const ss = String(Math.floor(((rec.durationMs || 0) % 60000) / 1000)).padStart(2, "0");
      const audioUrl = audioUrlCache[rec.id] || null;
      return `
        <div class="card" style="display:flex;flex-direction:column;gap:8px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <strong>🎙 ${escapeHtml(rec.title)} <small style="color:var(--muted);">(${mm}:${ss})</small></strong>
            <button class="btn danger" data-rdel="${rec.id}">🗑</button>
          </div>
          ${audioUrl ? `<audio controls src="${audioUrl}" style="width:100%;height:34px;"></audio>` : `<small style="color:var(--muted);">${ar ? "أعد استيراد الملف الصوتي لتشغيله أو تفريغه" : "Re-import audio file to play or transcribe"}</small>`}
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button class="btn primary" data-tr="${rec.id}">${ar ? "✦ تفريغ لنص (Gemini)" : "✦ Transcribe (Gemini)"}</button>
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
      const pullFile = async (fm) => {
        const bundle = await (await driveReq(`https://www.googleapis.com/drive/v3/files/${fm.id}?alt=media`)).json();
        const local = state.notes.find((x) => x.id === bundle.id);
        if (!local) {
          state.notes.push(Object.assign({}, bundle, { driveFileId: fm.id, isDirty: false }));
          pulled++;
        } else if (bundle.isSharedLive || local.isSharedLive) {
          const merged = mergeNoteBundles(local, bundle);
          merged.driveFileId = fm.id;
          merged.isDirty = merged.updatedAt > bundle.updatedAt;
          state.notes = state.notes.map((x) => (x.id === bundle.id ? merged : x));
          pulled++;
        } else if (bundle.updatedAt > local.updatedAt) {
          state.notes = state.notes.filter((x) => x.id !== bundle.id).concat(Object.assign({}, bundle, { driveFileId: fm.id, isDirty: false }));
          pulled++;
        }
      };

      for (const fm of remote.filter((f) => f.name.startsWith("note_") && f.name.endsWith(".json"))) {
        await pullFile(fm);
      }
      // Pull notes shared with me for live collaboration
      try {
        const sq = encodeURIComponent("sharedWithMe = true and name contains 'note_' and name contains '.json' and trashed = false");
        const sharedList = (await (await driveReq(`https://www.googleapis.com/drive/v3/files?q=${sq}&pageSize=100&fields=files(id,name)`)).json()).files || [];
        for (const sfm of sharedList) await pullFile(sfm);
      } catch {}

      for (const n of state.notes.filter((x) => x.isDirty)) {
        const fileName = `note_${n.id}.json`;
        const id = await uploadJsonMultipart(folderId, fileName, n, n.driveFileId || byName[fileName]?.id);
        n.driveFileId = id; n.isDirty = false; pushed++;
      }
      saveState(); renderAll();
      toast(`Synced OK • ↑${pushed} ↓${pulled}`);
    } catch (e) { toast("Sync error: " + e.message); }
  };

  // --- Live collaboration CRDT-style union merge (matches Android LiveCollabEngine) ---
  const mergeNoteBundles = (local, remote) => {
    const pickText = (remote.updatedAt || 0) >= (local.updatedAt || 0);
    const strokeMap = new Map();
    (local.strokes || []).forEach((s) => strokeMap.set(s.id, s));
    (remote.strokes || []).forEach((s) => strokeMap.set(s.id, s));
    const checkMap = new Map();
    (local.checklist || []).forEach((c) => checkMap.set(c.id, c));
    (remote.checklist || []).forEach((c) => {
      const prev = checkMap.get(c.id);
      if (!prev || pickText) checkMap.set(c.id, c);
    });
    const tags = Array.from(new Set([...(local.tagNames || []), ...(remote.tagNames || [])]));
    const collabs = Array.from(new Set([...(local.collaborators || []), ...(remote.collaborators || [])]));
    const strokes = Array.from(strokeMap.values());
    const maxPage = strokes.reduce((m, s) => Math.max(m, s.pageIndex || 0), 0) + 1;
    return Object.assign({}, local, {
      title: pickText ? (remote.title || local.title) : local.title,
      bodyText: pickText ? (remote.bodyText ?? local.bodyText) : local.bodyText,
      checklist: Array.from(checkMap.values()),
      strokes,
      tagNames: tags,
      collaborators: collabs,
      isSharedLive: true,
      pageCount: Math.max(local.pageCount || 1, remote.pageCount || 1, maxPage),
      updatedAt: Math.max(local.updatedAt || 0, remote.updatedAt || 0)
    });
  };

  const ensureLivePolling = () => {
    if (livePollTimer) { clearInterval(livePollTimer); livePollTimer = null; }
    livePollTimer = setInterval(async () => {
      const n = activeNote();
      if (!n || !n.isSharedLive || !n.driveFileId || !driveAccessToken) return;
      try {
        const remote = await (await driveReq(`https://www.googleapis.com/drive/v3/files/${n.driveFileId}?alt=media`)).json();
        const merged = mergeNoteBundles(n, remote);
        const changed = (merged.strokes || []).length !== (n.strokes || []).length ||
          merged.bodyText !== n.bodyText || merged.title !== n.title ||
          (merged.checklist || []).length !== (n.checklist || []).length;
        if (changed) {
          state.notes = state.notes.map((x) => (x.id === n.id ? merged : x));
          saveState();
          renderEditor();
          if ($("liveStatusPill")) $("liveStatusPill").textContent = prefs.lang === "ar" ? "● لايف (مُحدَّث)" : "● Live (synced)";
        }
        if (n.isDirty) {
          const folderId = await ensureDriveFolder();
          await uploadJsonMultipart(folderId, `note_${n.id}.json`, merged, n.driveFileId);
          merged.isDirty = false;
          saveState();
        }
      } catch {}
    }, 5000);
  };

  const renderCollabChips = () => {
    const n = activeNote();
    const box = $("collabList");
    if (!box || !n) return;
    const list = n.collaborators || [];
    box.innerHTML = list.map((email) => `
      <span class="collab-chip">${escapeHtml(email)} <button type="button" data-rm-collab="${escapeHtml(email)}">×</button></span>
    `).join("");
    box.querySelectorAll("[data-rm-collab]").forEach((btn) => {
      btn.onclick = () => {
        n.collaborators = (n.collaborators || []).filter((e) => e !== btn.dataset.rmCollab);
        n.isSharedLive = n.collaborators.length > 0;
        markDirty(n);
        renderCollabChips();
        applyThemeAndLang();
      };
    });
  };

  const inviteCollaborator = async () => {
    const ar = prefs.lang === "ar";
    const n = activeNote();
    const email = ($("collabEmailInput").value || "").trim().toLowerCase();
    if (!n || !email || !email.includes("@")) {
      toast(ar ? "أدخل بريد Google صحيح" : "Enter a valid Google email");
      return;
    }
    n.collaborators = Array.from(new Set([...(n.collaborators || []), email]));
    n.isSharedLive = true;
    markDirty(n);
    $("collabEmailInput").value = "";
    renderCollabChips();
    applyThemeAndLang();
    if (!driveAccessToken) {
      toast(ar ? "اربط Google Drive لتفعيل المشاركة اللايف" : "Connect Google Drive to send live invite");
      connectDrive();
      return;
    }
    try {
      const folderId = await ensureDriveFolder();
      if (!n.driveFileId) {
        n.driveFileId = await uploadJsonMultipart(folderId, `note_${n.id}.json`, n, null);
        n.isDirty = false;
      }
      await driveReq(`https://www.googleapis.com/drive/v3/files/${n.driveFileId}/permissions?sendNotificationEmail=true`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ type: "user", role: "writer", emailAddress: email })
      });
      saveState();
      toast(ar ? `تمت دعوة ${email} للمشاركة لايف ✓` : `Invited ${email} for live editing ✓`);
    } catch (err) {
      toast((ar ? "تعذرت الدعوة: " : "Invite error: ") + err.message);
    }
  };

  // --- Multi-format Export (.qnote, Word, PDF print, Plain Text) & Import (.qnote / .pptx) ---
  const safeFileBase = (t) => (t || "QalamNote").replace(/[^\w\u0600-\u06FF-]+/g, "_").slice(0, 48) || "QalamNote";

  const triggerDownload = (blob, filename) => {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 4000);
  };

  const formatPlainNoteText = (n) => {
    const parts = [];
    if (n.title) parts.push(n.title);
    if (n.bodyText) parts.push(n.bodyText);
    if ((n.checklist || []).length) {
      parts.push((n.checklist || []).map((c) => `${c.isChecked ? "☑" : "☐"} ${c.text}`).join("\n"));
    }
    (n.audioAttachments || []).forEach((r) => {
      if (r.summary) parts.push(`[${r.title} - Summary]\n${r.summary}`);
      if (r.transcript) parts.push(`[${r.title} - Transcript]\n${r.transcript}`);
    });
    return parts.join("\n\n").trim();
  };

  const exportNoteAsWord = (n) => {
    const ar = prefs.lang === "ar";
    const dir = ar ? "rtl" : "ltr";
    const tasksHtml = (n.checklist || []).map((c) => `<li>${c.isChecked ? "☑" : "☐"} ${escapeHtml(c.text)}</li>`).join("");
    const recHtml = (n.audioAttachments || []).map((r) =>
      (r.summary ? `<h3>${escapeHtml(r.title)} — ${ar ? "الملخص" : "Summary"}</h3><p>${escapeHtml(r.summary).replace(/\n/g, "<br/>")}</p>` : "") +
      (r.transcript ? `<h3>${escapeHtml(r.title)} — ${ar ? "النص" : "Transcript"}</h3><p>${escapeHtml(r.transcript).replace(/\n/g, "<br/>")}</p>` : "")
    ).join("");
    const docHtml = `<!DOCTYPE html><html dir="${dir}"><head><meta charset="utf-8"><title>${escapeHtml(n.title || "QalamNote")}</title></head>` +
      `<body style="font-family:Calibri,Arial,sans-serif;direction:${dir};text-align:${ar ? "right" : "left"};">` +
      `<h1>${escapeHtml(n.title || (ar ? "بدون عنوان" : "Untitled"))}</h1>` +
      `<p>${escapeHtml(n.bodyText || "").replace(/\n/g, "<br/>")}</p>` +
      (tasksHtml ? `<ul>${tasksHtml}</ul>` : "") + recHtml + `</body></html>`;
    const blob = new Blob(["\ufeff", docHtml], { type: "application/msword;charset=utf-8" });
    triggerDownload(blob, `${safeFileBase(n.title)}.doc`);
    toast(ar ? "تم تصدير ملف Word بنجاح ✓" : "Word document exported ✓");
  };

  const exportNoteAsPdfPrint = (n) => {
    const ar = prefs.lang === "ar";
    const dir = ar ? "rtl" : "ltr";
    const canvasImgs = Array.from(document.querySelectorAll(".ink-canvas")).map((cv, i) => {
      try {
        return `<div style="page-break-after:always;margin-top:16px;"><div style="font-size:11px;color:#64748b;">Page ${i + 1}</div><img src="${cv.toDataURL("image/png")}" style="width:100%;border:1px solid #e2e8f0;border-radius:8px;"/></div>`;
      } catch { return ""; }
    }).join("");
    const w = window.open("", "_blank");
    if (!w) { window.print(); return; }
    w.document.write(`<!DOCTYPE html><html dir="${dir}"><head><meta charset="utf-8"><title>${escapeHtml(n.title || "QalamNote")}</title>` +
      `<style>body{font-family:-apple-system,Arial,sans-serif;padding:24px;direction:${dir};line-height:1.6;}h1{margin-top:0;}</style></head><body>` +
      `<h1>${escapeHtml(n.title || "")}</h1><div>${escapeHtml(n.bodyText || "").replace(/\n/g, "<br/>")}</div>` +
      canvasImgs + `<script>setTimeout(()=>window.print(),300);<\/script></body></html>`);
    w.document.close();
  };

  const importPptxFile = async (file) => {
    const ar = prefs.lang === "ar";
    if (!window.JSZip) {
      toast(ar ? "مكتبة JSZip لم تُحمّل بعد — تأكد من الاتصال بالإنترنت." : "JSZip not loaded yet — check internet.");
      return;
    }
    toast(ar ? "جارٍ تحويل PowerPoint إلى صفحات..." : "Converting PowerPoint slides...");
    const zip = await window.JSZip.loadAsync(await file.arrayBuffer());
    const slideFiles = Object.keys(zip.files)
      .filter((k) => /^ppt\/slides\/slide\d+\.xml$/i.test(k))
      .sort((a, b) => Number(a.match(/(\d+)\.xml$/)[1]) - Number(b.match(/(\d+)\.xml$/)[1]));
    const sections = [];
    for (let i = 0; i < slideFiles.length; i++) {
      const xmlText = await zip.files[slideFiles[i]].async("text");
      const doc = new DOMParser().parseFromString(xmlText, "application/xml");
      const lines = Array.from(doc.getElementsByTagName("a:t")).map((t) => t.textContent || "").filter((s) => s.trim());
      sections.push(`--- ${ar ? "شريحة" : "Slide"} ${i + 1} ---\n${lines.join("\n")}`);
    }
    const baseName = file.name.replace(/\.pptx$/i, "");
    const n = {
      id: uid(), title: baseName, bodyText: sections.join("\n\n"), checklist: [],
      folderId: filter.mode === "FOLDER" ? filter.folderId : null, tagNames: ["PowerPoint"],
      collaborators: [], isSharedLive: false, lastEditedBy: "",
      isPinned: false, isFavorite: false, isLocked: false, isArchived: false, isDeleted: false,
      pageTemplate: "BLANK", paperColorHex: "#FFFFFF", pageCount: Math.max(1, slideFiles.length), ocrText: "",
      audioAttachments: [], imageAttachments: [], strokes: [],
      createdAt: nowMs(), updatedAt: nowMs(), syncVersion: 1, deviceId: prefs.deviceId,
      isDirty: true, driveFileId: null
    };
    state.notes.unshift(n);
    saveState();
    switchTab("page");
    openNoteInTab(n.id);
    toast(ar ? `تم استيراد ${slideFiles.length} شريحة ✓` : `Imported ${slideFiles.length} slides ✓`);
  };

  const testGeminiApiKey = async () => {
    const ar = prefs.lang === "ar";
    const key = ($("geminiKeyInput").value || "").trim();
    const model = $("geminiModelSelect").value || "gemini-2.5-flash";
    const st = $("geminiTestStatus");
    prefs.geminiApiKey = key;
    prefs.geminiModel = model;
    savePrefs();
    applyThemeAndLang();
    if (!key) {
      st.textContent = ar ? "أدخل المفتاح أولاً" : "Enter API key first";
      st.style.color = "#ef4444";
      return;
    }
    st.textContent = ar ? "جارٍ الاختبار..." : "Testing...";
    st.style.color = "var(--muted)";
    try {
      const models = Array.from(new Set([model, "gemini-2.5-flash", "gemini-2.0-flash"]));
      let okModel = null;
      let errMsg = "Request failed";
      for (const m of models) {
        const res = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${m}:generateContent`, {
          method: "POST",
          headers: { "Content-Type": "application/json", "x-goog-api-key": key },
          body: JSON.stringify({ contents: [{ parts: [{ text: "Reply OK" }] }] })
        });
        const j = await res.json();
        if (res.ok) { okModel = m; break; }
        errMsg = j?.error?.message || `HTTP ${res.status}`;
        if (res.status !== 404) break;
      }
      if (okModel) {
        prefs.geminiModel = okModel;
        savePrefs();
        applyThemeAndLang();
        st.textContent = ar ? `✓ يعمل بنجاح (${okModel})` : `✓ Working (${okModel})`;
        st.style.color = "#059669";
      } else {
        st.textContent = `✗ ${errMsg}`;
        st.style.color = "#ef4444";
      }
    } catch (e) {
      st.textContent = `✗ ${e.message}`;
      st.style.color = "#ef4444";
    }
  };

  const switchTab = (tab) => {
    activeTab = tab;
    document.querySelectorAll(".tab-btn").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
    $("viewPage").style.display = tab === "page" ? "flex" : "none";
    $("viewChecklist").style.display = tab === "checklist" ? "flex" : "none";
    $("viewMeetings").style.display = tab === "meetings" ? "flex" : "none";
    if (tab === "page") setTimeout(redrawAllCanvases, 30);
    if (tab === "meetings") renderRecordings();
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
      collaborators: [], isSharedLive: false, lastEditedBy: "",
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

  // Zoom controls
  if ($("zoomOutBtn")) $("zoomOutBtn").onclick = () => setNoteZoom(noteZoom - 0.25);
  if ($("zoomInBtn")) $("zoomInBtn").onclick = () => setNoteZoom(noteZoom + 0.25);
  if ($("zoomResetBtn")) $("zoomResetBtn").onclick = () => setNoteZoom(1);

  // Share / Export / Live Collab / Gemini Quick buttons
  if ($("geminiQuickBtn")) $("geminiQuickBtn").onclick = () => { openSettings(); setTimeout(() => $("geminiKeyInput").focus(), 100); };
  if ($("geminiBannerBtn")) $("geminiBannerBtn").onclick = () => { openSettings(); setTimeout(() => $("geminiKeyInput").focus(), 100); };
  if ($("testGeminiKeyBtn")) $("testGeminiKeyBtn").onclick = testGeminiApiKey;

  if ($("shareExportBtn")) $("shareExportBtn").onclick = () => $("shareModal").classList.add("open");
  if ($("closeShareBtn")) $("closeShareBtn").onclick = () => $("shareModal").classList.remove("open");
  if ($("exportQnoteBtn")) $("exportQnoteBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    triggerDownload(new Blob([JSON.stringify(n, null, 2)], { type: "application/json" }), `${safeFileBase(n.title)}.qnote`);
    $("shareModal").classList.remove("open");
    toast(prefs.lang === "ar" ? "تم تصدير ملف .qnote ✓" : "Exported .qnote file ✓");
  };
  if ($("exportWordBtn")) $("exportWordBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    exportNoteAsWord(n);
    $("shareModal").classList.remove("open");
  };
  if ($("exportPdfBtn")) $("exportPdfBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    exportNoteAsPdfPrint(n);
    $("shareModal").classList.remove("open");
  };
  if ($("copyPlainTextBtn")) $("copyPlainTextBtn").onclick = async () => {
    const n = activeNote(); if (!n) return;
    await navigator.clipboard.writeText(formatPlainNoteText(n));
    $("shareModal").classList.remove("open");
    toast(prefs.lang === "ar" ? "تم نسخ النص للمشاركة ✓" : "Copied plain text ✓");
  };

  if ($("liveShareBtn")) $("liveShareBtn").onclick = () => { renderCollabChips(); $("liveCollabModal").classList.add("open"); };
  if ($("closeLiveBtn")) $("closeLiveBtn").onclick = () => $("liveCollabModal").classList.remove("open");
  if ($("inviteCollabBtn")) $("inviteCollabBtn").onclick = inviteCollaborator;

  if ($("importAnyInput")) $("importAnyInput").onchange = async (e) => {
    const f = e.target.files?.[0]; if (!f) return;
    e.target.value = "";
    try {
      if (f.name.toLowerCase().endsWith(".pptx")) {
        await importPptxFile(f);
      } else {
        const parsed = JSON.parse(await f.text());
        if (Array.isArray(parsed.notes)) {
          parsed.notes.forEach((rn) => { state.notes = state.notes.filter((x) => x.id !== rn.id).concat(rn); });
          saveState(); renderAll();
        } else if (parsed.id && (parsed.title !== undefined || parsed.bodyText !== undefined)) {
          const imported = Object.assign({}, parsed, { isDirty: true });
          state.notes = state.notes.filter((x) => x.id !== imported.id).concat(imported);
          saveState(); openNoteInTab(imported.id);
        }
        toast(prefs.lang === "ar" ? "تم استيراد الملاحظة بنجاح ✓" : "Note imported ✓");
      }
    } catch (err) { toast("Import error: " + err.message); }
  };

  if ($("importAudioInput")) $("importAudioInput").onchange = async (e) => {
    const f = e.target.files?.[0]; if (!f) return;
    e.target.value = "";
    const n = activeNote(); if (!n) return;
    const id = uid();
    await saveAudioBlob(id, f);
    audioUrlCache[id] = URL.createObjectURL(f);
    n.audioAttachments = n.audioAttachments || [];
    n.audioAttachments.push({
      id, filePath: f.name, title: f.name.replace(/\.[^.]+$/, ""),
      durationMs: 0, createdAt: nowMs(), bookmarks: [],
      transcript: "", summary: "", languageHint: prefs.meetingLang || "AUTO"
    });
    markDirty(n);
    switchTab("meetings");
    renderRecordings();
    toast(prefs.lang === "ar" ? "تم استيراد الصوت — اضغط تفريغ (Gemini)" : "Audio imported — click Transcribe");
  };

  // --- Samsung Notes Top Popover Menus & Reading Mode ---
  const closePopovers = () => {
    $("insertPopover")?.classList.remove("open");
    $("morePopover")?.classList.remove("open");
  };
  if ($("insertMenuBtn")) $("insertMenuBtn").onclick = (e) => {
    e.stopPropagation();
    const was = $("insertPopover").classList.contains("open");
    closePopovers();
    if (!was) $("insertPopover").classList.add("open");
  };
  if ($("moreMenuBtn")) $("moreMenuBtn").onclick = (e) => {
    e.stopPropagation();
    const was = $("morePopover").classList.contains("open");
    closePopovers();
    if (!was) $("morePopover").classList.add("open");
  };
  document.addEventListener("click", (e) => {
    if (!e.target.closest(".menu-anchor")) closePopovers();
  });
  if ($("openMeetingsMenuBtn")) $("openMeetingsMenuBtn").onclick = () => { closePopovers(); switchTab("meetings"); };
  if ($("openChecklistMenuBtn")) $("openChecklistMenuBtn").onclick = () => { closePopovers(); switchTab("checklist"); };
  if ($("insertImageInput")) $("insertImageInput").onchange = async (e) => {
    closePopovers();
    const f = e.target.files?.[0]; if (!f) return;
    e.target.value = "";
    const n = activeNote(); if (!n) return;
    const reader = new FileReader();
    reader.onload = () => {
      n.imageAttachments = n.imageAttachments || [];
      n.imageAttachments.push({
        id: uid(), filePath: f.name, dataUrl: String(reader.result),
        caption: f.name, pageIndex: 0, posX: 36, posY: 120, widthDp: 220, heightDp: 170
      });
      markDirty(n);
      switchTab("page");
      renderStackedPages();
      toast(prefs.lang === "ar" ? "تم إدراج الصورة — اسحبها وحركها وكبّرها من الزاوية!" : "Image inserted — drag to move & corner to resize!");
    };
    reader.readAsDataURL(f);
  };
  if ($("insertPdfInput")) $("insertPdfInput").onchange = async (e) => {
    closePopovers();
    const f = e.target.files?.[0]; if (!f) return;
    e.target.value = "";
    const n = activeNote(); if (!n) return;
    const ar = prefs.lang === "ar";
    if (!window.pdfjsLib) {
      toast(ar ? "مكتبة PDF لم تُحمّل بعد — تأكد من الاتصال بالإنترنت." : "PDF.js not loaded yet — check internet.");
      return;
    }
    try {
      window.pdfjsLib.GlobalWorkerOptions.workerSrc = "https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js";
      toast(ar ? "جارٍ إدراج صفحات PDF داخل نفس الملاحظة..." : "Inserting PDF pages into this note...");
      const pdf = await window.pdfjsLib.getDocument({ data: await f.arrayBuffer() }).promise;
      n.pdfPageImages = n.pdfPageImages || {};
      const maxPages = Math.min(pdf.numPages, 40);
      for (let i = 1; i <= maxPages; i++) {
        const page = await pdf.getPage(i);
        const vp = page.getViewport({ scale: 1.35 });
        const cv = document.createElement("canvas");
        cv.width = Math.round(vp.width);
        cv.height = Math.round(vp.height);
        await page.render({ canvasContext: cv.getContext("2d"), viewport: vp }).promise;
        n.pdfPageImages[i - 1] = cv.toDataURL("image/jpeg", 0.82);
      }
      n.pageCount = Math.max(n.pageCount || 1, maxPages);
      n.pdfPageCount = maxPages;
      markDirty(n);
      switchTab("page");
      renderStackedPages();
      updatePageIndicator();
      toast(ar ? `تم إدراج ${maxPages} صفحة PDF — اكتب عليها وارفع لفوق لإضافة صفحات جديدة!` : `Inserted ${maxPages} PDF pages — pull up to add more!`);
    } catch (err) {
      toast("PDF error: " + err.message);
    }
  };
  if ($("readingModeBtn")) $("readingModeBtn").onclick = () => {
    isReadingMode = !isReadingMode;
    activeSubStrip = null;
    if ($("subStrip")) $("subStrip").style.display = "none";
    applyThemeAndLang();
    renderStackedPages();
  };

  // --- Floating Sub-Strip (Text Color / Highlight / Pen Settings) ---
  const renderSubStrip = (kind) => {
    const strip = $("subStrip");
    if (!strip) return;
    if (!kind || activeSubStrip === kind) {
      activeSubStrip = null;
      strip.style.display = "none";
      return;
    }
    activeSubStrip = kind;
    strip.style.display = "flex";
    const n = activeNote(); if (!n) return;
    const fmt = ensureFormat(n);
    const ar = prefs.lang === "ar";
    if (kind === "TEXT_COLOR") {
      const colors = ["#F1F5F9", "#0F172A", "#2563EB", "#DC2626", "#059669", "#7C3AED", "#EA580C", "#CA8A04"];
      strip.innerHTML = `<small style="color:var(--muted);">${ar ? "لون النص:" : "Text:"}</small>` +
        colors.map((c) => `<div class="swatch ${fmt.textColorHex === c ? "active" : ""}" style="background:${c};border:1px solid #64748b;" data-tc="${c}"></div>`).join("") +
        `<button class="btn" id="tcAutoBtn">${ar ? "تلقائي" : "Auto"}</button>`;
      strip.querySelectorAll("[data-tc]").forEach((el) => el.onclick = () => {
        fmt.textColorHex = el.dataset.tc; markDirty(n); renderStackedPages(); renderSubStrip(null);
      });
      $("tcAutoBtn").onclick = () => { fmt.textColorHex = null; markDirty(n); renderStackedPages(); renderSubStrip(null); };
    } else if (kind === "TEXT_HIGHLIGHT") {
      const bgs = [null, "#FEF08A", "#BBF7D0", "#BAE6FD", "#FBCFE8", "#DDD6FE", "#FED7AA", "#334155"];
      strip.innerHTML = `<small style="color:var(--muted);">${ar ? "تظليل:" : "Highlight:"}</small>` +
        bgs.map((c) => `<div class="swatch ${fmt.highlightHex === c ? "active" : ""}" style="background:${c || "transparent"};border:1px solid #64748b;border-radius:6px;display:inline-flex;align-items:center;justify-content:center;font-size:11px;" data-hc="${c || ""}">${c ? "" : "×"}</div>`).join("");
      strip.querySelectorAll("[data-hc]").forEach((el) => el.onclick = () => {
        fmt.highlightHex = el.dataset.hc || null; markDirty(n); renderStackedPages(); renderSubStrip(null);
      });
    } else if (kind === "PEN") {
      strip.innerHTML = `
        <select class="btn" id="penToolSelect">
          <option value="FOUNTAIN" ${activePenTool === "FOUNTAIN" ? "selected" : ""}>${ar ? "حبر سائل" : "Fountain"}</option>
          <option value="BALLPOINT" ${activePenTool === "BALLPOINT" ? "selected" : ""}>${ar ? "قلم جاف" : "Ballpoint"}</option>
          <option value="MARKER" ${activePenTool === "MARKER" ? "selected" : ""}>${ar ? "ماركر" : "Marker"}</option>
          <option value="HIGHLIGHTER" ${activePenTool === "HIGHLIGHTER" ? "selected" : ""}>${ar ? "هايلايتر" : "Highlighter"}</option>
        </select>
        <input type="range" id="penWidth" min="2" max="20" value="${activePenWidth}" style="width:110px;" />
        ${INK_COLORS.map((c) => `<div class="swatch ${activeInkColor === c ? "active" : ""}" style="background:${c};border:1px solid #64748b;" data-ic="${c}"></div>`).join("")}
      `;
      $("penToolSelect").onchange = (e) => activePenTool = e.target.value;
      $("penWidth").oninput = (e) => activePenWidth = Number(e.target.value);
      strip.querySelectorAll("[data-ic]").forEach((el) => el.onclick = () => {
        activeInkColor = el.dataset.ic;
        strip.querySelectorAll("[data-ic]").forEach((x) => x.classList.remove("active"));
        el.classList.add("active");
      });
    }
  };

  // --- Circular Mode Switcher (Text ⇄ Pen) ---
  if ($("modeSwitchCircleBtn")) $("modeSwitchCircleBtn").onclick = () => {
    inputMode = inputMode === "TEXT" ? "PEN" : "TEXT";
    activeSubStrip = null;
    if ($("subStrip")) $("subStrip").style.display = "none";
    if (inputMode === "PEN" && prefs.theme === "dark" && activeInkColor === "#0F172A") activeInkColor = "#FFFFFF";
    applyThemeAndLang();
    redrawAllCanvases();
  };

  // Text formatting tools (Samsung Notes screenshots 1 & 4)
  if ($("txtChecklistBtn")) $("txtChecklistBtn").onclick = () => switchTab("checklist");
  if ($("txtColorBtn")) $("txtColorBtn").onclick = () => renderSubStrip("TEXT_COLOR");
  if ($("txtHighlightBtn")) $("txtHighlightBtn").onclick = () => renderSubStrip("TEXT_HIGHLIGHT");
  if ($("txtGeminiBtn")) $("txtGeminiBtn").onclick = () => { openSettings(); setTimeout(() => $("geminiKeyInput").focus(), 100); };
  if ($("fontSizeSelect")) $("fontSizeSelect").onchange = (e) => {
    const n = activeNote(); if (!n) return;
    ensureFormat(n).fontSizeSp = Number(e.target.value);
    markDirty(n); renderStackedPages();
  };
  if ($("txtUndoBtn")) $("txtUndoBtn").onclick = () => {
    const n = activeNote(); if (!n || !textUndoStack.length) return;
    textRedoStack.push(n.bodyText || "");
    n.bodyText = textUndoStack.pop();
    markDirty(n); renderStackedPages();
  };
  if ($("txtRedoBtn")) $("txtRedoBtn").onclick = () => {
    const n = activeNote(); if (!n || !textRedoStack.length) return;
    textUndoStack.push(n.bodyText || "");
    n.bodyText = textRedoStack.pop();
    markDirty(n); renderStackedPages();
  };
  const toggleFmt = (key) => {
    const n = activeNote(); if (!n) return;
    const f = ensureFormat(n);
    f[key] = !f[key];
    markDirty(n); applyThemeAndLang(); renderStackedPages();
  };
  if ($("txtBoldBtn")) $("txtBoldBtn").onclick = () => toggleFmt("isBold");
  if ($("txtItalicBtn")) $("txtItalicBtn").onclick = () => toggleFmt("isItalic");
  if ($("txtUnderlineBtn")) $("txtUnderlineBtn").onclick = () => toggleFmt("isUnderline");
  if ($("txtStrikeBtn")) $("txtStrikeBtn").onclick = () => toggleFmt("isStrikethrough");
  if ($("txtAlignBtn")) $("txtAlignBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    const f = ensureFormat(n);
    if (!f.alignCenter && !f.alignEnd) { f.alignCenter = true; f.alignEnd = false; }
    else if (f.alignCenter) { f.alignCenter = false; f.alignEnd = true; }
    else { f.alignCenter = false; f.alignEnd = false; }
    markDirty(n); applyThemeAndLang(); renderStackedPages();
  };
  if ($("txtIndentBtn")) $("txtIndentBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    const f = ensureFormat(n);
    f.indentLevel = ((f.indentLevel || 0) + 1) % 4;
    markDirty(n); applyThemeAndLang(); renderStackedPages();
  };
  if ($("txtNumListBtn")) $("txtNumListBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    const count = (n.bodyText || "").split("\n").filter((l) => /^\s*\d+\./.test(l)).length + 1;
    const p = (!n.bodyText || n.bodyText.endsWith("\n")) ? `${count}. ` : `\n${count}. `;
    n.bodyText = (n.bodyText || "") + p; markDirty(n); renderStackedPages();
  };
  if ($("txtBulListBtn")) $("txtBulListBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    const p = (!n.bodyText || n.bodyText.endsWith("\n")) ? "• " : "\n• ";
    n.bodyText = (n.bodyText || "") + p; markDirty(n); renderStackedPages();
  };

  // Pen tools (Samsung Notes screenshots 2 & 3)
  const setPenActive = (tool, btnId) => {
    activePenTool = tool;
    ["penSelectBtn", "highlighterSelectBtn", "eraserSelectBtn"].forEach((id) => $(id)?.classList.toggle("active", id === btnId));
  };
  if ($("penSelectBtn")) $("penSelectBtn").onclick = () => {
    if (activePenTool !== "HIGHLIGHTER" && activePenTool !== "ERASER_STROKE") renderSubStrip("PEN");
    else setPenActive("FOUNTAIN", "penSelectBtn");
  };
  if ($("highlighterSelectBtn")) $("highlighterSelectBtn").onclick = () => {
    if (activePenTool === "HIGHLIGHTER") renderSubStrip("PEN");
    else setPenActive("HIGHLIGHTER", "highlighterSelectBtn");
  };
  if ($("eraserSelectBtn")) $("eraserSelectBtn").onclick = () => {
    setPenActive("ERASER_STROKE", "eraserSelectBtn");
    activeSubStrip = null; if ($("subStrip")) $("subStrip").style.display = "none";
  };
  if ($("penGeminiBtn")) $("penGeminiBtn").onclick = () => { openSettings(); setTimeout(() => $("geminiKeyInput").focus(), 100); };
  if ($("penLockBtn")) $("penLockBtn").onclick = () => {
    penLockedStylusOnly = !penLockedStylusOnly;
    applyThemeAndLang();
    toast(prefs.lang === "ar"
      ? (penLockedStylusOnly ? "تم قفل اللمس — القلم فقط يكتب 🔒" : "تم فتح الرسم باللمس والقلم 🔓")
      : (penLockedStylusOnly ? "Stylus-only palm lock ON 🔒" : "Touch & stylus unlocked 🔓"));
  };
  if ($("penSettingsToggleBtn")) $("penSettingsToggleBtn").onclick = () => renderSubStrip("PEN");

  document.querySelectorAll(".tab-btn").forEach((b) => b.onclick = () => switchTab(b.dataset.tab));
  if ($("undoStrokeBtn")) $("undoStrokeBtn").onclick = () => {
    const n = activeNote(); if (!n || !strokeUndoStack.length) return;
    n.strokes = JSON.parse(strokeUndoStack.pop());
    markDirty(n); redrawAllCanvases();
  };
  if ($("clearStrokesBtn")) $("clearStrokesBtn").onclick = () => {
    const n = activeNote(); if (!n) return;
    strokeUndoStack.push(JSON.stringify(n.strokes || []));
    n.strokes = []; markDirty(n); redrawAllCanvases();
  };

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
  $("geminiKeyInput").oninput = (e) => { prefs.geminiApiKey = e.target.value.trim(); savePrefs(); applyThemeAndLang(); };
  $("geminiModelSelect").onchange = (e) => { prefs.geminiModel = e.target.value; savePrefs(); applyThemeAndLang(); };
  $("meetingLangSelect").onchange = (e) => { prefs.meetingLang = e.target.value; savePrefs(); };
  $("driveClientIdInput").oninput = (e) => { prefs.driveClientId = e.target.value.trim(); savePrefs(); };
  $("driveConnectBtn").onclick = connectDrive;
  $("driveSyncNowBtn").onclick = syncWithDrive;

  $("exportJsonBtn").onclick = () => {
    const manifest = { version: 1, exportedAt: nowMs(), deviceId: prefs.deviceId, folders: state.folders, notes: state.notes };
    triggerDownload(new Blob([JSON.stringify(manifest, null, 2)], { type: "application/json" }), `QalamNotes_Backup_${Date.now()}.json`);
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
  initPinchAndZoom();
  ensureLivePolling();
  renderAll();
})();
