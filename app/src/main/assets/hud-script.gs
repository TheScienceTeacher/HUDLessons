// Classroom HUD bridge, version 25 (Version 25 added: the HUD Lessons phone app's WORKSHEET MAKER: full-screen pictures of a YouTube clip as Google Slides, in Classroom HUD / Worksheets. Version 24: the YT Transcripts phone app sends finished lessons to the Lesson inbox, and reads the set-up the planner leaves for it. Version 23: WordWall homework is now also checked by itself ONCE A DAY, at about 6 am, so the phone checker is up to date even when the HUD is closed: run hwDailyOn once from this editor to switch it on, hwDailyOff to stop it. Version 22: the TIME each WordWall homework took is kept too, column H of 'HW WordWall'; rows without it are read once more. Version 21: WordWall now sends its results as JSON, not XML: both are read, and the rows that were stored as "?" are read again. Version 20 added: the QUESTIONS of each WordWall homework, for the paper version. Version 19 added: HOMEWORK, the WordWall results of the homework set, for the H/W button. Version 18 added: VIDEO DECKS, a Google Slides file that the lesson's YouTube clip fills, for S19. Version 17 added: the slides of a Google Slides presentation as pictures, and the whole presentation as a PDF, so S19 can print the slides you tick. Version 16 added: older worksheet slides go in the bin when newer ones are made. Version 15 added: worksheet slides, made from worksheet text files. Version 14 added: the Lesson inbox folder in Google Drive, for lesson text files. Version 13 added: the scramble and turns of every Cube solve in the Cube leaderboard tab. Version 12 added: the Cube leaderboard tab for the planner's Rubik's Cube window. Version 11 added: the transcript (captions) of a YouTube video, for the HUD's player. Version 10 added: it can read your Google Slides (the Google Slides permission). Version 9 added: the script can UPDATE ITSELF (the HUD sends it the newest text; one-time set-up in the HUD, Google script panel). Version 8 added: your Google Slides list for S19, and putting each lesson's note on the end of its Google Calendar title). Version 7 added: the IPAD GROUPS relay, so up to 15 iPads can join with a 4-digit PIN for group questions and a music pad (open the web app address with ?a=ipad on each iPad); keeps everything from version 6:  the Phone scanner folder in Drive, so papers scanned on your phone reach the planner and the class and quiz reach the phone; and the PAD RELAY, so an iPad becomes a large remote Launchpad for the planner (open the web app address with ?a=pad on the iPad); keeps everything from version 5: the program itself in Drive, phone photos for the Camera unit, signature, Google Form quizzes, school calendar events). Paste into Extensions > Apps Script, then Deploy > Manage deployments > pencil > Version: New version > Deploy. Then run "authorise" once and press Allow.
// The HUD keeps one block on each group's tab, starting at the cell that says "◆ Classroom HUD ◆". Everything you typed elsewhere on the tab is never touched.
// Drive: ALL the HUD's data is kept in your Drive folder "Classroom HUD" (LessonHUD-data.json, the one before it, and one dated copy a day for a week).
var KEY = '';
var SHEET_ID = '';   // the Google Sheet to use (blank = the sheet this script is attached to)
var VERSION = 25;
var MARK = '◆ Classroom HUD ◆';
var TW = 60;                // columns reserved for the readable tables
var NCH = 6;                // columns of the HUD data table: kind, key, part, parts, text, note
var DRIVE_FOLDER = 'Classroom HUD', DRIVE_FILE = 'LessonHUD-data.json', DRIVE_PREV = 'LessonHUD-previous.json', DRIVE_BK = 'LessonHUD-backup-';

function out_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
// A line the planner has not filled in yet still looks like a word between percent signs: treat that as blank, never as a real id.
function unfilled_(v) { return /^%[A-Z]+%$/.test(String(v)); }
function book_() { return (SHEET_ID && !unfilled_(SHEET_ID)) ? SpreadsheetApp.openById(SHEET_ID) : SpreadsheetApp.getActive(); }
function badKey_(k) {
  if (unfilled_(KEY)) return { ok: false, error: 'This script has no key yet. In the planner press "Copy the script" (Plan, then Open the bridge set-up) and paste it over this one, or type the planner\'s key between the quotes on the line that starts var KEY at the top, then Deploy a New version.' };
  return k === KEY ? null : { ok: false, error: 'The key does not match' };
}
function find_(sh) {
  var f = sh.createTextFinder(MARK).matchCase(true).matchEntireCell(false).findNext();
  return f ? { r: f.getRow(), c: f.getColumn() } : null;
}
function trim_(s) { return String(s == null ? '' : s).replace(/^\s+|\s+$/g, ''); }

// Run this ONE time from the editor (choose "authorise" in the function list, press Run, then Review permissions > Allow).
// It makes Google ask for the Sheet, Calendar, Drive and Forms permissions together (it makes a tiny test form and bins it at once).
function authorise() {
  DriveApp.getRootFolder(); CalendarApp.getDefaultCalendar(); book_();
  try { SlidesApp.openById('authorise'); } catch (e) {}   // asks for the Google Slides permission too
  try { ScriptApp.getOAuthToken(); UrlFetchApp.fetch('https://script.googleapis.com/v1/projects/' + ScriptApp.getScriptId() + '/content', { headers: { Authorization: 'Bearer ' + ScriptApp.getOAuthToken() }, muteHttpExceptions: true }); } catch (e) {}   // asks for the self-update permission too
  var f = FormApp.create('HUD permission test'); DriveApp.getFileById(f.getId()).setTrashed(true);
  return 'OK: the HUD bridge may use your Sheet, Calendar, Drive and Forms';
}

function doGet(e) {
  var p = (e && e.parameter) || {};
  if (p.a === 'pad' || (!p.a && !p.k)) return padPage_(p);                  // the iPad pad page (no key: the pad code is its password)
  if (p.a === 'ipad') return ipadPage_(p);                                   // the iPad groups page (no key: the PIN is its password)
  if (badKey_(p.k)) return out_(badKey_(p.k));
  try {
    if (p.a === 'ping') { var b = book_(); return out_({ ok: true, v: VERSION, sheet: b.getName(), tabs: b.getSheets().length, upd: 1, wsfull: 1 }); }
    if (p.a === 'updcheck') return out_(updcheck_());
    if (p.a === 'tabs') {
      return out_({ ok: true, tabs: book_().getSheets().map(function (s) { return { n: s.getName(), r: s.getLastRow(), c: s.getLastColumn(), g: s.getSheetId() }; }) });
    }
    if (p.a === 'peek') {
      var sh = book_().getSheetByName(p.tab);
      if (!sh) return out_({ ok: true, found: false });
      var nr = Math.min(+p.rows || 100, sh.getLastRow()), nc = Math.min(+p.cols || 12, sh.getLastColumn());
      return out_({ ok: true, found: true, rows: sh.getLastRow(), cols: sh.getLastColumn(), values: nr > 0 && nc > 0 ? sh.getRange(1, 1, nr, nc).getDisplayValues() : [] });
    }
    if (p.a === 'read') return out_(read_(p));
    if (p.a === 'dinfo') return out_(dinfo_());
    if (p.a === 'dget') return out_(dget_(p));
    if (p.a === 'cal') {
      var cal = p.cal ? CalendarApp.getCalendarsByName(p.cal)[0] : CalendarApp.getDefaultCalendar();
      if (!cal) return out_({ ok: false, error: 'No calendar called ' + p.cal });
      var evs = cal.getEvents(new Date(p.from + 'T00:00:00'), new Date(p.to + 'T00:00:00')).map(function (ev) {
        var col = ''; try { col = ev.getColor() || ''; } catch (x) {}      // the colour you gave the lesson in Google Calendar (1 to 11), blank = the calendar's own colour
        return { t: ev.getTitle(), s: ev.getStartTime().toISOString(), e: ev.getEndTime().toISOString(), allDay: ev.isAllDayEvent(), col: col };
      });
      var calCol = ''; try { calCol = cal.getColor() || ''; } catch (x) {}
      return out_({ ok: true, events: evs, calCol: calCol });
    }
    if (p.a === 'lbget') return out_(lbget_());                                    // v12: the Cube leaderboard tab
    if (p.a === 'yt') return out_(yt_(p));                                         // v11: the transcript of a YouTube video
    if (p.a === 'hwq') return out_(hwq_(p));                                    // v20: the questions and answers of each WordWall homework (for the paper version)
    if (p.a === 'hw') return out_(hw_(p));                                      // v19: who has done the WordWall homework, and their scores
    if (p.a === 'vdeck') return out_(vdeck_(p));                                // v18: a Google Slides deck that one YouTube video fills (made once for each video)
    if (p.a === 'slidepng') return out_(slidepng_(p));                          // v17: one slide of a Google Slides file as a picture (for the tick list and for printing)
    if (p.a === 'slidepdf') return out_(slidepdf_(p));                          // v17: one Google Slides file as a PDF (for printing from S19)
    if (p.a === 'slideinfo') return out_(slideinfo_(p));                        // v10: the text (and notes) of one Google Slides file
    if (p.a === 'slides') return out_(slides_(p));                              // S19: your Google Slides, newest first
    if (p.a === 'calt') return out_(calt_(p));                                  // a lesson's note on the end of its calendar title
    if (p.a === 'hlist') return out_(hlist_(p));
    if (p.a === 'hget') return out_(hget_(p));
    if (p.a === 'ilist') return out_(ilist_());
    if (p.a === 'iget') return out_(iget_(p));
    if (p.a === 'dsig') return out_(dsig_(p));
    if (p.a === 'formres') return out_(formres_(p));
    if (p.a === 'formfind') return out_(formfind_(p));
    if (p.a === 'padpoll') return out_(padpoll_(p.c, p.after));
    if (p.a === 'padlayout') return out_(padlayout_(p.c));
    if (p.a === 'gpoll') return out_(gpoll_(p.c, p.after, p.mafter));
    if (p.a === 'plist') return out_(plist_());
    if (p.a === 'pget') return out_(pget_(p));
    if (p.a === 'phone') return out_(phone_());                                      // v24: the phone app's set-up
    if (p.a === 'llist') return out_(llist_());                                    // v14: the Lesson inbox folder
    if (p.a === 'lget') return out_(lget_(p));
    if (p.a === 'wlist') return out_(wlist_());                                    // v15: worksheet text files, and the result of a slides job
    if (p.a === 'wsget') return out_(wsget_(p));
    if (p.a === 'pputg') return out_(pput_({ n: p.n, text: p.text }));      // the phone sends a small batch this way when the browser will not let it POST
  } catch (x) { return out_({ ok: false, error: String(x && x.message ? x.message : x) }); }
  return out_({ ok: false, error: 'Unknown request' });
}

// ---- version 17: one slide as a picture (base64 PNG). ?a=slidepng&id=<file id>&page=<slide object id>
function slidepng_(p) {
  var id = String(p.id || '').replace(/[^\w-]/g, ''), pg = String(p.page || '').replace(/[^\w.:-]/g, '');
  if (!id || !pg) return { ok: false, error: 'No slide was named' };
  var hd = { Authorization: 'Bearer ' + ScriptApp.getOAuthToken() }, r, why = '';
  try {
    r = UrlFetchApp.fetch('https://docs.google.com/presentation/d/' + id + '/export/png?pageid=' + encodeURIComponent(pg), { headers: hd, muteHttpExceptions: true });
    if (r.getResponseCode() === 200 && /^image\//.test(String(r.getHeaders()['Content-Type'] || 'image/png'))) return { ok: true, mime: 'image/png', b64: Utilities.base64Encode(r.getBlob().getBytes()) };
    why = 'Google answered ' + r.getResponseCode();
  } catch (x) { why = String(x && x.message ? x.message : x); }
  try {
    r = UrlFetchApp.fetch('https://slides.googleapis.com/v1/presentations/' + id + '/pages/' + encodeURIComponent(pg) + '/thumbnail?thumbnailProperties.thumbnailSize=LARGE&thumbnailProperties.mimeType=PNG', { headers: hd, muteHttpExceptions: true });
    if (r.getResponseCode() === 200) { var u = JSON.parse(r.getContentText()).contentUrl, im = UrlFetchApp.fetch(u, { muteHttpExceptions: true }); if (im.getResponseCode() === 200) return { ok: true, mime: 'image/png', b64: Utilities.base64Encode(im.getBlob().getBytes()) }; }
  } catch (x2) {}
  return { ok: false, error: 'The picture of that slide could not be fetched (' + why + ')' };
}

// ---- version 17: one Google Slides presentation as a PDF (base64), so the HUD can print it without opening Google Slides. ?a=slidepdf&id=<file id>
function slidepdf_(p) {
  var id = String(p.id || '').replace(/[^\w-]/g, '');
  if (!id) return { ok: false, error: 'No presentation was named' };
  var f = DriveApp.getFileById(id), by = f.getAs('application/pdf').getBytes();
  if (by.length > 25000000) return { ok: false, error: 'This presentation is too big to print from the HUD (over 25 MB as a PDF). Open it in Google Slides to print it.' };
  return { ok: true, name: f.getName(), size: by.length, b64: Utilities.base64Encode(by) };
}

// ---- version 16: put older worksheet presentations in the bin (only Google Slides files that are in Classroom HUD / Worksheets)
function wsdel_(b) {
  var ids = b.ids || [], fo = sub_('Worksheets'), fid = fo.getId(), n = 0;
  for (var i = 0; i < ids.length && i < 60; i++) {
    try {
      var f = DriveApp.getFileById(String(ids[i])), ok = false, ps = f.getParents();
      while (ps.hasNext()) if (ps.next().getId() === fid) ok = true;
      if (ok && f.getMimeType() === 'application/vnd.google-apps.presentation' && !f.isTrashed()) { f.setTrashed(true); n++; }
    } catch (x) {}
  }
  return { ok: true, n: n };
}

// ---- version 15: worksheet slides. Worksheet text files ("Worksheet 12 - 9d - Title.txt") live in the Lesson inbox folder. The planner reads one, works out the slides
// (heading, text, which words are red, the diagram picture) and sends them here; this makes the Google Slides file in Classroom HUD / Worksheets.
function wlist_() {
  var fo = sub_('Lesson inbox'), out = [];
  function walk(f, depth) {
    var it = f.getFiles();
    while (it.hasNext() && out.length < 200) { var x = it.next(), n = x.getName(); if (/^Worksheet\s+\d+.*\.txt$/i.test(n)) out.push({ n: n, id: x.getId(), size: x.getSize(), t: x.getLastUpdated().getTime() }); }
    if (depth < 2) { var d = f.getFolders(); while (d.hasNext()) walk(d.next(), depth + 1); }
  }
  walk(fo, 0);
  return { ok: true, list: out, folder: fo.getUrl() };
}
function wsget_(p) {
  var v = CacheService.getScriptCache().get('ws_' + String(p.jid || ''));
  if (!v) return { ok: true, found: false };
  var r = {}; try { r = JSON.parse(v); } catch (x) {}
  return { ok: true, found: true, res: r };
}
function wsslides_(b) {
  var jid = String(b.jid || '').replace(/[^\w-]/g, '').slice(0, 60), cache = CacheService.getScriptCache(), res;
  if (jid) { var was = cache.get('ws_' + jid); if (was) { try { return JSON.parse(was); } catch (x) {} } }
  try { res = wsmake_(b); } catch (x) { res = { ok: false, error: String(x && x.message ? x.message : x) }; }
  if (jid) cache.put('ws_' + jid, JSON.stringify(res), 21600);
  return res;
}
function wsmake_(b) {
  var list = b.slides || [], imgs = b.imgs || [], title = String(b.title || 'Worksheet').slice(0, 120);
  if (!list.length) return { ok: false, error: 'No slides were sent' };
  if (list.length > 90) return { ok: false, error: 'Too many slides (' + list.length + ')' };
  var pres = SlidesApp.create(title), W = pres.getPageWidth(), H = pres.getPageHeight(), first = pres.getSlides()[0];
  var blobs = imgs.map(function (s, i) { try { return Utilities.newBlob(Utilities.base64Decode(String(s)), 'image/png', 'diagram' + i + '.png'); } catch (x) { return null; } });
  var mark = function (tr, n, ranges, fn) { (ranges || []).forEach(function (r) { var s = Math.max(0, +r[0] || 0), e = Math.min(n, +r[1] || 0); if (e > s) { try { fn(tr.getRange(s, e).getTextStyle()); } catch (x) {} } }); };
  for (var i = 0; i < list.length; i++) {
    var d = list[i] || {}, sl = pres.appendSlide(SlidesApp.PredefinedLayout.BLANK), blob = d.img == null ? null : blobs[+d.img], top = 58;
    if (d.bg) { try { sl.getBackground().setSolidFill(String(d.bg)); } catch (x) {} }
    var hb = sl.insertTextBox(String(d.h || ' '), 20, 10, W - 40, 42);
    hb.getText().getTextStyle().setFontFamily('Arial').setFontSize(+d.hs || 20).setBold(true).setForegroundColor(String(d.hc || '#0b3d91'));
    if (d.tag) { var tg = sl.insertTextBox(String(d.tag), W - 300, H - 26, 290, 20); tg.getText().getTextStyle().setFontFamily('Arial').setFontSize(9).setForegroundColor('#777777'); try { tg.getText().getParagraphStyle().setParagraphAlignment(SlidesApp.ParagraphAlignment.END); } catch (x) {} }
    var bw = blob ? Math.round((W - 40) * 0.46) : W - 40;
    if (blob) {
      try {
        var iw = W - 40 - bw - 10, ih = H - top - 30, r = +d.ir || 0.62, w2 = iw, h2 = Math.round(iw * r); if (h2 > ih) { h2 = ih; w2 = Math.round(ih / r); }
        sl.insertImage(blob, 20 + bw + 10 + Math.round((iw - w2) / 2), top, w2, h2);
      } catch (x) { bw = W - 40; }
    }
    var txt = String(d.t == null ? '' : d.t);
    if (txt) {
      var tr = sl.insertTextBox(txt, 20, top, bw, H - top - 28).getText(), n = txt.length;
      tr.getTextStyle().setFontFamily('Arial').setFontSize(+d.fs || 16).setForegroundColor('#111111').setBold(false);
      mark(tr, n, d.bold, function (st) { st.setBold(true); });
      mark(tr, n, d.red, function (st) { st.setForegroundColor('#d00000').setBold(true); });
      mark(tr, n, d.grey, function (st) { st.setForegroundColor('#888888'); });
    }
  }
  first.remove(); pres.saveAndClose();
  var f = DriveApp.getFileById(pres.getId()), fo = sub_('Worksheets');
  try { f.moveTo(fo); } catch (x) { try { fo.addFile(f); } catch (y) {} }
  return { ok: true, id: pres.getId(), url: 'https://docs.google.com/presentation/d/' + pres.getId() + '/edit', n: list.length, folder: fo.getUrl() };
}

// ---- version 25: the HUD Lessons phone app's worksheet maker. Full-screen pictures (base64) become slides: a new Google Slides file in
// Classroom HUD / Worksheets named after the clip, or added to the end of the one it made before. b: { jid, title, id, mime, imgs:[base64] }
function wsfull_(b) {
  var jid = String(b.jid || '').replace(/[^\w-]/g, '').slice(0, 60), cache = CacheService.getScriptCache(), res;
  if (jid) { var was = cache.get('wf_' + jid); if (was) { try { return JSON.parse(was); } catch (x) {} } }
  try { res = wsfullMake_(b); } catch (x) { res = { ok: false, error: String(x && x.message ? x.message : x) }; }
  if (jid && res.ok) cache.put('wf_' + jid, JSON.stringify(res), 21600);
  return res;
}
function wsfullMake_(b) {
  var imgs = b.imgs || [], mime = /^image\/(png|jpeg)$/.test(String(b.mime)) ? String(b.mime) : 'image/png', id = String(b.id || '').replace(/[^\w-]/g, '');
  var title = String(b.title || 'Worksheet').replace(/\s+/g, ' ').replace(/^\s+|\s+$/g, '').slice(0, 120) || 'Worksheet', pres, made = false;
  if (!imgs.length) return { ok: false, error: 'No pictures were sent' };
  if (imgs.length > 40) return { ok: false, error: 'Too many pictures (' + imgs.length + ')' };
  if (id) { try { pres = SlidesApp.openById(id); } catch (x) { return { ok: false, error: 'That Google Slides file could not be opened (was it deleted?)' }; } }
  else { pres = SlidesApp.create(title); made = true; }
  var W = pres.getPageWidth(), H = pres.getPageHeight(), first = made ? pres.getSlides()[0] : null;
  for (var i = 0; i < imgs.length; i++) {
    var blob = Utilities.newBlob(Utilities.base64Decode(String(imgs[i])), mime, 'step' + (i + 1) + (mime === 'image/png' ? '.png' : '.jpg'));
    var sl = pres.appendSlide(SlidesApp.PredefinedLayout.BLANK), im = sl.insertImage(blob);
    try { sl.getBackground().setSolidFill('#ffffff'); } catch (x) {}
    var iw = im.getWidth(), ih = im.getHeight(), s = Math.min(W / iw, H / ih), w = iw * s, h = ih * s;
    im.setWidth(w).setHeight(h).setLeft((W - w) / 2).setTop((H - h) / 2);          // as big as the slide allows, in the middle
  }
  if (first) first.remove();
  pres.saveAndClose();
  if (made) { var f = DriveApp.getFileById(pres.getId()), fo = sub_('Worksheets'); try { f.moveTo(fo); } catch (x) { try { fo.addFile(f); } catch (y) {} } }
  return { ok: true, id: pres.getId(), url: 'https://docs.google.com/presentation/d/' + pres.getId() + '/edit', n: SlidesApp.openById(pres.getId()).getSlides().length, title: title };
}

// ---- version 24: the YT Transcripts phone app. pset: the planner leaves the phone's set-up (the lesson format, the classes and the next free slot)
// in Classroom HUD / Phone set-up.json. phone: the app reads it. lput: the app puts a finished lesson text file in Classroom HUD / Lesson inbox,
// where the planner adds it by itself (into its slot and onto the next empty period of the class).
function pset_(b) {
  var fo = folder_(), name = 'Phone set-up.json', it = fo.getFilesByName(name), text = String(b.text == null ? '' : b.text);
  if (text.length < 20 || text.length > 400000) return { ok: false, error: 'The phone set-up was empty or too big' };
  if (it.hasNext()) it.next().setContent(text); else fo.createFile(name, text, 'application/json');
  return { ok: true };
}
function phone_() {
  var it = folder_().getFilesByName('Phone set-up.json');
  if (!it.hasNext()) return { ok: true, found: false };
  return { ok: true, found: true, text: it.next().getBlob().getDataAsString('UTF-8') };
}
function lput_(b) {
  var name = String(b.name || '').replace(/[\\/:*?"<>|]+/g, ' ').replace(/\s+/g, ' ').trim(), text = String(b.text == null ? '' : b.text);
  if (!/^Lesson\s+\d+ - .+\.txt$/i.test(name) || name.length > 160) return { ok: false, error: 'The lesson file name should look like Lesson 12 - 9d - Title.txt' };
  if (text.indexOf('=== S2 TASKS ===') < 0) return { ok: false, error: 'This is not a lesson text: it has no === S2 TASKS === part' };
  var fo = sub_('Lesson inbox'), it = fo.getFilesByName(name);
  if (it.hasNext()) it.next().setContent(text); else fo.createFile(name, text, 'text/plain');
  return { ok: true, name: name, folder: fo.getUrl() };
}

// ---- version 14: the Lesson inbox. Lesson text files named "Lesson 12 - 9d - Title.txt" in the folder Classroom HUD / Lesson inbox (and in folders inside it)
function llist_() {
  var fo = sub_('Lesson inbox'), out = [], plan = '';
  function walk(f, depth) {
    var it = f.getFiles();
    while (it.hasNext() && out.length < 200) {
      var x = it.next(), n = x.getName();
      if (/^inbox-plan\.txt$/i.test(n)) { if (!plan) plan = x.getBlob().getDataAsString('UTF-8').slice(0, 4000); continue; }
      if (!/^Lesson\s+\d+.*\.txt$/i.test(n)) continue;
      out.push({ n: n, id: x.getId(), size: x.getSize(), t: x.getLastUpdated().getTime() });
    }
    if (depth < 2) { var d = f.getFolders(); while (d.hasNext()) walk(d.next(), depth + 1); }
  }
  walk(fo, 0);
  return { ok: true, list: out, plan: plan, folder: fo.getUrl() };
}
function lget_(p) {
  var f; try { f = DriveApp.getFileById(String(p.id || '')); } catch (x) { return { ok: true, found: false }; }
  if (!/^(Lesson|Worksheet)\s+\d+.*\.txt$/i.test(f.getName())) return { ok: true, found: false };
  var t = f.getBlob().getDataAsString('UTF-8'), off = +p.off || 0, len = +p.len || 450000;
  var c = t.charCodeAt(off + len - 1); if (c >= 0xD800 && c <= 0xDBFF) len++;
  return { ok: true, found: true, size: t.length, off: off, text: t.substr(off, len), n: f.getName() };
}

// ---- version 8: Google Slides list for S19 (search by name, newest first; only files you own or can open)
function slides_(p) {
  var q = trim_(p.q).replace(/\\/g, ' ').replace(/'/g, ' '), n = Math.min(+p.n || 40, 100), list = [], it, f, seen = 0;
  var query = "mimeType = 'application/vnd.google-apps.presentation' and trashed = false" + (q ? " and title contains '" + q + "'" : '');
  it = DriveApp.searchFiles(query);
  while (it.hasNext() && seen < 400) {
    f = it.next(); seen++;
    list.push({ id: f.getId(), name: f.getName(), url: f.getUrl(), upd: f.getLastUpdated().getTime() });
  }
  list.sort(function (a, b) { return b.upd - a.upd; });
  return { ok: true, files: list.slice(0, n), more: seen >= 400 };
}

// ---- version 8: change the title of one calendar event (the planner sends the start and end of the lesson, the title it knows and the title it wants).
// Only an event that starts at that moment and still has the old (or already the new) title is touched; nothing else in the calendar is changed.
function calt_(p) {
  var cal = p.cal ? CalendarApp.getCalendarsByName(p.cal)[0] : CalendarApp.getDefaultCalendar();
  if (!cal) return { ok: false, error: 'No calendar called ' + p.cal };
  var s = new Date(p.s), e = new Date(p.e), from = String(p.from == null ? '' : p.from), to = String(p.to == null ? '' : p.to);
  if (isNaN(s.getTime()) || isNaN(e.getTime())) return { ok: false, error: 'The lesson time was not understood' };
  if (!to) return { ok: false, error: 'No new title was sent' };
  var evs = cal.getEvents(new Date(s.getTime() - 60000), new Date(e.getTime() + 60000)), found = 0, done = 0;
  evs.forEach(function (ev) {
    if (Math.abs(ev.getStartTime().getTime() - s.getTime()) > 60000) return;
    var t = ev.getTitle();
    if (t === from) { found++; if (t !== to) { ev.setTitle(to); done++; } }
    else if (t === to) { found++; }
  });
  return { ok: true, found: found, done: done };
}

// ---- Google Drive: the whole HUD in one file
function folder_() { var it = DriveApp.getFoldersByName(DRIVE_FOLDER); return it.hasNext() ? it.next() : DriveApp.createFolder(DRIVE_FOLDER); }
function file_(name) { var it = folder_().getFilesByName(name); return it.hasNext() ? it.next() : null; }
function dinfo_() {
  var fo = folder_(), f = file_(DRIVE_FILE);
  if (!f) return { ok: true, found: false, folder: fo.getUrl() };
  var d = {}; try { d = JSON.parse(f.getDescription() || '{}'); } catch (x) {}
  return { ok: true, found: true, size: f.getSize(), updated: f.getLastUpdated().getTime(), savedAt: d.savedAt || '', device: d.device || '', len: d.len || 0, url: f.getUrl(), folder: fo.getUrl() };
}
function dget_(p) {
  var f = file_(p.f === 'prev' ? DRIVE_PREV : DRIVE_FILE);
  if (!f) return { ok: true, found: false };
  var t = f.getBlob().getDataAsString('UTF-8'), off = +p.off || 0, len = +p.len || 500000;
  var c = t.charCodeAt(off + len - 1); if (c >= 0xD800 && c <= 0xDBFF) len++;        // never cut a character in half
  return { ok: true, found: true, size: t.length, off: off, text: t.substr(off, len) };
}
function ymd_() { var d = new Date(), z = function (n) { return (n < 10 ? '0' : '') + n; }; return d.getFullYear() + z(d.getMonth() + 1) + z(d.getDate()); }
function dput_(b) {
  var fo = folder_(), tmp = 'LessonHUD-upload-' + String(b.id || 'x').replace(/[^A-Za-z0-9]/g, '') + '.part', it = fo.getFilesByName(tmp), f = it.hasNext() ? it.next() : null;
  var i = +b.i || 0, n = +b.n || 1, text = String(b.text == null ? '' : b.text);
  if (i === 0) { if (f) f.setTrashed(true); f = fo.createFile(tmp, text, 'text/plain'); }
  else { if (!f) return { ok: false, error: 'The upload lost its first part: try again' }; f.setContent(f.getBlob().getDataAsString('UTF-8') + text); }
  if (i < n - 1) return { ok: true, part: i };
  var cur = file_(DRIVE_FILE);                                      // the file that was current becomes "previous"
  if (cur) { var pv = file_(DRIVE_PREV); if (pv) pv.setTrashed(true); cur.setName(DRIVE_PREV); }
  f.setName(DRIVE_FILE);
  f.setDescription(JSON.stringify({ savedAt: b.savedAt || '', device: b.device || '', len: +b.len || 0 }));
  var bk = DRIVE_BK + ymd_() + '.json'; if (!file_(bk)) f.makeCopy(bk, fo);        // one dated copy a day, the last seven kept
  var all = [], it2 = fo.getFiles(); while (it2.hasNext()) { var g = it2.next(); if (g.getName().indexOf(DRIVE_BK) === 0) all.push(g); }
  all.sort(function (a, c) { return a.getName() < c.getName() ? 1 : -1; });
  all.slice(7).forEach(function (g) { g.setTrashed(true); });
  return { ok: true, done: true, size: f.getSize() };
}

// the class list (column under the marker) and the HUD data rows; "want" = which rows to send the text of ("core", "lesson:KEY")
function read_(p) {
  var sh = book_().getSheetByName(p.tab);
  if (!sh) return { ok: true, found: false, tab: false };
  var at = find_(sh);
  if (!at) return { ok: true, found: false, tab: true };
  var last = sh.getLastRow(), list = [], rows = [], want = {}, i;
  String(p.want || '').split(',').forEach(function (w) { if (w) want[w] = 1; });
  if (last >= at.r + 2) {
    var lv = sh.getRange(at.r + 2, at.c, last - at.r - 1, 1).getValues();
    for (i = 0; i < lv.length; i++) { var t = trim_(lv[i][0]); if (!t) break; list.push(t); }
  }
  var cc = at.c + 2 + TW;
  if (last >= at.r + 1 && sh.getMaxColumns() >= cc + NCH - 1) {
    var cv = sh.getRange(at.r + 1, cc, last - at.r, NCH).getValues();
    for (i = 0; i < cv.length; i++) {
      if (!cv[i][0]) break;
      var kind = String(cv[i][0]), key = String(cv[i][1]), send = want[kind] || want[kind + ':' + key];
      rows.push([kind, key, +cv[i][2] || 0, +cv[i][3] || 1, send ? String(cv[i][4]) : null, String(cv[i][5] || '')]);
    }
  }
  return { ok: true, found: true, tab: true, at: at, list: list, rows: rows, upd: String(sh.getRange(at.r, at.c + 1).getValue()) };
}

function doPost(e) {
  var b;
  try { b = JSON.parse(e.postData.contents); } catch (x) { return out_({ ok: false, error: 'Could not read the data' }); }
  if (badKey_(b.k)) return out_(badKey_(b.k));
  var lock = LockService.getScriptLock();
  try { lock.waitLock(20000); } catch (x2) { return out_({ ok: false, error: 'The sheet is busy: try again in a moment' }); }
  try { return out_(b.a === 'lput' ? lput_(b) : b.a === 'pset' ? pset_(b) : b.a === 'wsslides' ? wsslides_(b) : b.a === 'wsfull' ? wsfull_(b) : b.a === 'wsdel' ? wsdel_(b) : b.a === 'lbput' ? lbput_(b) : b.a === 'selfupdate' ? selfupdate_(b) : b.a === 'dput' ? dput_(b) : b.a === 'hput' ? hput_(b) : b.a === 'hdel' ? hdel_(b) : b.a === 'idel' ? idel_(b) : b.a === 'caladd' ? caladd_(b) : b.a === 'formnew' ? formnew_(b) : b.a === 'pput' ? pput_(b, true) : b.a === 'padput' ? padput_(b) : b.a === 'gput' ? gput_(b) : b.a === 'gkick' ? gkick_(b) : b.a === 'gclose' ? gclose_(b) : b.a === 'pdel' ? pdel_(b) : write_(b)); }
  catch (x3) { return out_({ ok: false, error: String(x3 && x3.message ? x3.message : x3) }); }
  finally { lock.releaseLock(); }
}

// b: { tab, create, cls, upd, since, list:[names], rows:[[...]] readable tables, bold:[row numbers], core:[data rows], lessons:[{key, rows}], drop:[lesson keys] }
function write_(b) {
  var bk = book_(), sh = bk.getSheetByName(b.tab), i;
  if (!sh) {
    if (!b.create) return { ok: false, error: 'There is no tab called ' + b.tab };
    sh = bk.insertSheet(b.tab);
  }
  var at = find_(sh);
  if (!at) at = { r: 1, c: sh.getLastColumn() > 0 ? sh.getLastColumn() + 2 : 1 };
  else if (b.since != null && String(sh.getRange(at.r, at.c + 1).getValue()) !== String(b.since)) return { ok: false, conflict: true, error: 'The sheet changed while syncing' };
  var cc = at.c + 2 + TW, last = sh.getLastRow(), keep = [];
  if (last >= at.r + 1 && sh.getMaxColumns() >= cc + NCH - 1) {
    var old = sh.getRange(at.r + 1, cc, last - at.r, NCH).getValues();
    for (i = 0; i < old.length; i++) { if (!old[i][0]) break; keep.push(old[i].map(String)); }
  }
  var drop = {}, repl = {};
  (b.drop || []).forEach(function (k) { drop[k] = 1; });
  (b.lessons || []).forEach(function (l) { repl[l.key] = 1; });
  var rows = keep.filter(function (r) { return r[0] === 'lesson' && !drop[r[1]] && !repl[r[1]]; }).concat(b.core || []);
  (b.lessons || []).forEach(function (l) { rows = rows.concat(l.rows); });
  var list = b.list || [], tr = b.rows || [], w = 1;
  tr.forEach(function (r) { if (r.length > w) w = r.length; });
  w = Math.min(w, TW);
  var W = 2 + TW + NCH, needR = at.r + Math.max(tr.length, rows.length, list.length) + 3, needC = at.c + W - 1;
  if (sh.getMaxRows() < needR) sh.insertRowsAfter(sh.getMaxRows(), needR - sh.getMaxRows());
  if (sh.getMaxColumns() < needC) sh.insertColumnsAfter(sh.getMaxColumns(), needC - sh.getMaxColumns());
  var rng = sh.getRange(at.r, at.c, sh.getMaxRows() - at.r + 1, W);
  rng.clear();
  rng.setNumberFormat('@');                       // plain text: nothing is turned into a date or a formula
  sh.getRange(at.r, at.c).setValue(MARK + '  ' + String(b.cls || '')).setFontWeight('bold');
  sh.getRange(at.r, at.c + 1).setValue(String(b.upd || ''));
  sh.getRange(at.r + 1, at.c).setValue('Class list: add or remove a name here and the HUD follows (no gaps)').setFontWeight('bold').setBackground('#e8f0fe');
  if (list.length) sh.getRange(at.r + 2, at.c, list.length, 1).setValues(list.map(function (n) { return [String(n)]; }));
  if (tr.length) {
    var data = tr.map(function (r) { var c = r.slice(0, w).map(function (x) { return x == null ? '' : x; }); while (c.length < w) c.push(''); return c; });
    sh.getRange(at.r, at.c + 2, data.length, w).setValues(data);
    (b.bold || []).forEach(function (r) { if (r >= 1 && r <= data.length) sh.getRange(at.r + r - 1, at.c + 2, 1, w).setFontWeight('bold').setBackground('#e8f0fe'); });
  }
  sh.getRange(at.r, cc).setValue('HUD data: the HUD reads this to restore the group. Please do not edit.').setFontWeight('bold');
  if (rows.length) {
    sh.getRange(at.r + 1, cc, rows.length, NCH).setValues(rows.map(function (r) { var c = r.slice(0, NCH).map(function (x) { return x == null ? '' : String(x); }); while (c.length < NCH) c.push(''); return c; }));
  }
  try { sh.setColumnWidth(at.c, 260); } catch (x) {}
  return { ok: true, at: at, names: list.length, rows: rows.length };
}


// ---- version 4: your signature picture from Drive (images whose name contains "signature" or "autograph")
function dsig_(p) {
  var q = String(p.q || 'signature').replace(/[^A-Za-z0-9 _-]/g, '');
  var it = DriveApp.searchFiles("(title contains '" + q + "' or title contains 'autograph') and trashed = false"), out = [], others = [], n = 0;
  while (it.hasNext() && n < 40) {
    var f = it.next(); n++;
    var mime = f.getMimeType();
    if (mime.indexOf('image/') !== 0) { others.push(f.getName()); continue; }
    if (out.length >= 6) continue;
    var blob = f.getBlob(), bytes = blob.getBytes();
    out.push({ id: f.getId(), name: f.getName(), mime: mime, size: bytes.length, updated: f.getLastUpdated().getTime(), data: bytes.length <= 1500000 ? Utilities.base64Encode(bytes) : '' });
  }
  return { ok: true, files: out, others: others.slice(0, 6) };
}

// ---- version 4: events in your Google Calendar (all-day; a calendar of its own, so nothing of yours is touched)
function caladd_(b) {
  var name = String(b.cal || 'HUD school calendar'), cs = CalendarApp.getCalendarsByName(name), cal = cs.length ? cs[0] : CalendarApp.createCalendar(name);
  var added = 0, skipped = 0, evs = b.events || [];
  for (var i = 0; i < evs.length && i < 400; i++) {
    var e = evs[i], t = String(e.t || '').slice(0, 200), d = String(e.d || ''), en = String(e.e || e.d || '');
    if (!t || !/^\d{4}-\d\d-\d\d$/.test(d)) continue;
    var a = new Date(d + 'T00:00:00'), z = new Date((/^\d{4}-\d\d-\d\d$/.test(en) ? en : d) + 'T00:00:00'); z.setDate(z.getDate() + 1);
    var norm = function (s) { return String(s || '').toLowerCase().replace(/\b(y\d+|year \d+|ks\d)\b/g, '').replace(/[^a-z0-9]+/g, ' ').replace(/^\s+|\s+$/g, ''); };
    var have = cal.getEvents(a, z).filter(function (x) { return x.getTitle() === t; });
    if (!have.length) { try { have = CalendarApp.getDefaultCalendar().getEvents(a, z).filter(function (x) { return norm(x.getTitle()) === norm(t); }); } catch (x2) {} }      // already in the calendar you use every day
    if (have.length) { skipped++; continue; }
    var ev = cal.createAllDayEvent(t, a, z); if (e.k) { try { ev.setDescription('Added by the Classroom HUD (' + e.k + ')'); if (e.k === 'as' || e.k === 'ps' || e.k === 'sl') ev.setColor(CalendarApp.EventColor.RED); } catch (x) {} }
    added++;
  }
  return { ok: true, added: added, skipped: skipped, cal: name };
}

// ---- version 4: a quiz in Google Forms (marks itself) and its results
// b: { token, title, desc, names:[...], qs:[{ t, o:[options], c: index of the right one, p: points, w: why, k: 'mcq' | 'para' }] }
function formnew_(b) {
  var form = FormApp.create(String(b.title || 'Homework quiz').slice(0, 120));
  form.setIsQuiz(true); form.setCollectEmail(false); form.setAllowResponseEdits(false); form.setShuffleQuestions(true); form.setProgressBar(true);
  try { form.setLimitOneResponsePerUser(false); } catch (x) {}
  form.setDescription(String(b.desc || '').slice(0, 800));
  form.setConfirmationMessage('Thank you! Your answers have been sent to your teacher.');
  var names = b.names || [];
  if (names.length) { var ni = form.addListItem(); ni.setTitle('Your name').setChoiceValues(names).setRequired(true); }
  else form.addTextItem().setTitle('Your name').setRequired(true);
  (b.qs || []).forEach(function (q) {
    var t = String(q.t || '').slice(0, 600), pts = Math.max(0, +q.p || 1), item;
    if (q.k === 'para') { item = form.addParagraphTextItem(); item.setTitle(t); try { item.setPoints(pts); } catch (x1) {} item.setRequired(false); return; }
    item = form.addMultipleChoiceItem(); item.setTitle(t).setPoints(pts).setRequired(true);
    var ch = (q.o || []).map(function (o, i) { return item.createChoice(String(o).slice(0, 300), i === +q.c); });
    item.setChoices(ch);
    if (q.w) { try { item.setFeedbackForCorrect(FormApp.createFeedback().setText(String(q.w).slice(0, 500)).build()); item.setFeedbackForIncorrect(FormApp.createFeedback().setText(String(q.w).slice(0, 500)).build()); } catch (x2) {} }
  });
  try { form.setPublished(true); } catch (x3) {}
  try { form.setAcceptingResponses(true); } catch (x4) {}
  var o = { id: form.getId(), url: form.getPublishedUrl(), edit: form.getEditUrl(), title: form.getTitle() };
  if (b.token) PropertiesService.getScriptProperties().setProperty('hq_' + String(b.token).replace(/[^A-Za-z0-9]/g, ''), JSON.stringify(o));
  return { ok: true, id: o.id, url: o.url, edit: o.edit };
}
function formfind_(p) {
  var v = PropertiesService.getScriptProperties().getProperty('hq_' + String(p.token || '').replace(/[^A-Za-z0-9]/g, ''));
  if (!v) return { ok: true, found: false };
  var o = JSON.parse(v); o.ok = true; o.found = true; return o;
}
function formres_(p) {
  var form = FormApp.openById(String(p.id)), items = form.getItems(), idx = {}, info = [], max = 0, i;
  for (i = 0; i < items.length; i++) {
    var it = items[i], pts = 0, ty = String(it.getType());
    try { if (ty === 'MULTIPLE_CHOICE') pts = it.asMultipleChoiceItem().getPoints(); else if (ty === 'PARAGRAPH_TEXT') pts = it.asParagraphTextItem().getPoints(); else if (ty === 'TEXT') pts = it.asTextItem().getPoints(); else if (ty === 'CHECKBOX') pts = it.asCheckboxItem().getPoints(); } catch (x) {}
    idx[it.getId()] = i; info.push({ t: it.getTitle(), ty: ty, p: pts }); max += pts;
  }
  var rs = form.getResponses(), out = [];
  for (i = 0; i < rs.length; i++) {
    var r = rs[i], irs = r.getItemResponses(), a = [], s = [], tot = 0, nm = '', j;
    for (j = 0; j < items.length; j++) { a.push(''); s.push(null); }
    for (j = 0; j < irs.length; j++) {
      var k = idx[irs[j].getItem().getId()]; if (k == null) continue;
      var ans = irs[j].getResponse(); a[k] = Array.isArray(ans) ? ans.join('; ') : String(ans);
      var sc = irs[j].getScore(); if (sc != null) { s[k] = sc; tot += sc; }
      if (k === 0 && /name/i.test(info[0].t)) nm = a[k];
    }
    out.push({ rid: r.getId(), ts: r.getTimestamp().getTime(), name: nm, score: tot, a: a, s: s });
  }
  return { ok: true, title: form.getTitle(), max: max, items: info, responses: out, open: form.isAcceptingResponses() };
}

// ---- version 5: the program itself in Drive (folder "Classroom HUD"): "Versions" = every version the HUD saved (compressed), "Updates" = new versions you drop in
//      yourself (any .html file), "Camera inbox" = photos from a phone for the Camera unit
function sub_(name) { var fo = folder_(), it = fo.getFoldersByName(name); return it.hasNext() ? it.next() : fo.createFolder(name); }
function hlist_(p) {
  var nm = p.w === 'updates' ? 'Updates' : 'Versions', fo = sub_(nm), it = fo.getFiles(), out = [];
  while (it.hasNext()) {
    var f = it.next(), d = {}; try { d = JSON.parse(f.getDescription() || '{}'); } catch (x) {}
    out.push({ n: f.getName(), id: f.getId(), size: f.getSize(), t: f.getLastUpdated().getTime(), v: d.v || '', built: d.built || '', sha: d.sha || '', len: d.len || 0 });
  }
  out.sort(function (a, c) { return c.t - a.t; });
  return { ok: true, list: out.slice(0, 40), folder: fo.getUrl() };
}
function findIn_(fo, id) { var it = fo.getFiles(); while (it.hasNext()) { var f = it.next(); if (f.getId() === id) return f; } return null; }
function hget_(p) {
  var fo = sub_(p.w === 'updates' ? 'Updates' : 'Versions'), f = findIn_(fo, p.id);
  if (!f) return { ok: true, found: false };
  var t = f.getBlob().getDataAsString('UTF-8'), off = +p.off || 0, len = +p.len || 450000;
  var c = t.charCodeAt(off + len - 1); if (c >= 0xD800 && c <= 0xDBFF) len++;
  return { ok: true, found: true, size: t.length, off: off, text: t.substr(off, len) };
}
function hput_(b) {
  var fo = sub_('Versions'), tmp = 'LessonHUD-upload-h' + String(b.id || 'x').replace(/[^A-Za-z0-9]/g, '') + '.part', it = fo.getFilesByName(tmp), f = it.hasNext() ? it.next() : null;
  var i = +b.i || 0, n = +b.n || 1, text = String(b.text == null ? '' : b.text);
  if (i === 0) { if (f) f.setTrashed(true); f = fo.createFile(tmp, text, 'text/plain'); }
  else { if (!f) return { ok: false, error: 'The upload lost its first part: try again' }; f.setContent(f.getBlob().getDataAsString('UTF-8') + text); }
  if (i < n - 1) return { ok: true, part: i };
  var name = String(b.name || 'LessonHUD-html.gz64').replace(/[^A-Za-z0-9._-]/g, '_'), old = fo.getFilesByName(name);
  while (old.hasNext()) old.next().setTrashed(true);
  f.setName(name); f.setDescription(JSON.stringify({ v: b.v || '', built: b.built || '', sha: b.sha || '', len: +b.len || 0 }));
  var all = [], it2 = fo.getFiles(); while (it2.hasNext()) { var g = it2.next(); if (g.getName().indexOf('LessonHUD-html-') === 0) all.push(g); }
  all.sort(function (a, c) { return c.getLastUpdated().getTime() - a.getLastUpdated().getTime(); });
  all.slice(15).forEach(function (g) { g.setTrashed(true); });          // the 15 newest versions are kept
  return { ok: true, done: true, size: f.getSize(), name: name };
}
function hdel_(b) { var f = findIn_(sub_('Versions'), b.id); if (f) f.setTrashed(true); return { ok: true }; }
function ilist_() {
  var fo = sub_('Camera inbox'), it = fo.getFiles(), out = [];
  while (it.hasNext()) { var f = it.next(), mt = f.getMimeType(); if (mt.indexOf('image/') !== 0) continue; out.push({ n: f.getName(), id: f.getId(), size: f.getSize(), t: f.getDateCreated().getTime(), m: mt }); }
  out.sort(function (a, c) { return c.t - a.t; });
  return { ok: true, list: out.slice(0, 12), folder: fo.getUrl() };
}
function iget_(p) {
  var f = findIn_(sub_('Camera inbox'), p.id); if (!f) return { ok: true, found: false };
  var t = Utilities.base64Encode(f.getBlob().getBytes()), off = +p.off || 0, len = +p.len || 600000;
  return { ok: true, found: true, size: t.length, off: off, text: t.substr(off, len), m: f.getMimeType() };
}
function idel_(b) { var f = findIn_(sub_('Camera inbox'), b.id); if (f) f.setTrashed(true); return { ok: true }; }

// ---- version 6: the phone scanner (Drive folder "Classroom HUD" > "Phone scanner")
//      setup.json = the classes, card numbers, quiz key and today's absentees (the planner puts it there), scan-....json = a batch of scanned papers (the phone puts it there)
function pname_(n) { return String(n == null ? '' : n).replace(/[^A-Za-z0-9._-]/g, '_').slice(0, 90); }
function plist_() {
  var fo = sub_('Phone scanner'), it = fo.getFiles(), out = [];
  while (it.hasNext()) { var f = it.next(); out.push({ n: f.getName(), id: f.getId(), size: f.getSize(), t: f.getLastUpdated().getTime() }); }
  out.sort(function (a, c) { return c.t - a.t; });
  return { ok: true, list: out.slice(0, 80), folder: fo.getUrl() };
}
function pget_(p) {
  var it = sub_('Phone scanner').getFilesByName(pname_(p.n));
  if (!it.hasNext()) return { ok: true, found: false };
  var f = it.next();
  return { ok: true, found: true, text: f.getBlob().getDataAsString('UTF-8'), t: f.getLastUpdated().getTime() };
}
function pput_(b, held) {                                  // held = the caller (doPost) already holds the script lock
  var n = pname_(b.n), text = String(b.text == null ? '' : b.text);
  if (!n) return { ok: false, error: 'No file name' };
  if (text.length > 900000) return { ok: false, error: 'That is too big for one file' };
  var lock = LockService.getScriptLock();
  if (!held) { try { lock.waitLock(20000); } catch (x) { return { ok: false, error: 'Busy: try again in a moment' }; } }
  try {
    var fo = sub_('Phone scanner'), it = fo.getFilesByName(n);
    if (it.hasNext()) it.next().setContent(text); else fo.createFile(n, text, 'application/json');
    var all = [], it2 = fo.getFiles(); while (it2.hasNext()) { var g = it2.next(); if (g.getName().indexOf('scan-') === 0) all.push(g); }
    all.sort(function (a, c) { return c.getLastUpdated().getTime() - a.getLastUpdated().getTime(); });
    all.slice(200).forEach(function (g) { g.setTrashed(true); });          // the 200 newest batches are kept
    return { ok: true, saved: n };
  } finally { if (!held) lock.releaseLock(); }
}
function pdel_(b) { var it = sub_('Phone scanner').getFilesByName(pname_(b.n)); while (it.hasNext()) it.next().setTrashed(true); return { ok: true }; }

// ---- version 6: the PAD RELAY. An iPad (or any browser) opens  <web app address>?a=pad  and becomes a large remote Launchpad / grid for the planner.
//      The planner puts the pad's look (colours, names) in the script cache and polls for presses; presses wait in the cache for a few hours (nothing goes to Drive).
//      The six-letter pad code made in the planner is the pad's password: it only works while the planner has the relay switched on.
var PAD_TTL = 21600;
var PAD_HTML = "<!doctype html>\n<html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no,viewport-fit=cover\"><meta name=\"apple-mobile-web-app-capable\" content=\"yes\"><title>Planner pad</title>\n<style>\n:root { color-scheme: dark; }\n* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }\nhtml, body { margin: 0; height: 100%; background: #020617; color: #e2e8f0; font-family: -apple-system, 'Segoe UI', system-ui, sans-serif; overflow: hidden; overscroll-behavior: none; touch-action: manipulation; -webkit-user-select: none; user-select: none; }\nbody { display: flex; flex-direction: column; height: 100vh; height: 100dvh; padding: env(safe-area-inset-top) env(safe-area-inset-right) env(safe-area-inset-bottom) env(safe-area-inset-left); }\n#top { flex: 0 0 auto; display: flex; align-items: center; gap: 10px; padding: 6px 12px; background: #0b1220; border-bottom: 1px solid #1e293b; font-size: 0.9rem; }\n#top b { font-size: 1rem; color: #fde047; } #st { flex: 1; text-align: right; color: #94a3b8; font-weight: 700; font-size: 0.82rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; } #st.ok { color: #86efac; } #st.bad { color: #fca5a5; }\n#top button { width: 42px; height: 34px; border-radius: 9px; border: 1px solid #475569; background: #1e293b; color: #fff; font-size: 1.05rem; }\n#login { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 14px; padding: 20px; text-align: center; }\n#login[hidden], #pad[hidden] { display: none; }\n#login input { width: min(88vw, 340px); font-size: 2rem; letter-spacing: 0.3em; text-align: center; text-transform: uppercase; padding: 10px; border-radius: 12px; border: 2px solid #fde047; background: #0f172a; color: #fde047; -webkit-user-select: text; user-select: text; }\n#login button { padding: 12px 26px; border-radius: 12px; border: 0; background: #15803d; color: #fff; font-size: 1.1rem; font-weight: 800; }\n#pad { flex: 1; min-height: 0; display: grid; gap: 8px; padding: 10px; }\n.k { position: relative; min-width: 0; min-height: 0; border-radius: 16px; border: 3px solid rgba(255,255,255,0.22); background: linear-gradient(rgba(0,0,0,0.35), rgba(0,0,0,0.35)), var(--c, #0f172a); color: #fff; display: flex; align-items: center; justify-content: center; text-align: center; font-weight: 900; font-size: clamp(0.8rem, 2.2vmin, 1.6rem); line-height: 1.05; padding: 3px; overflow: hidden; touch-action: manipulation; text-shadow: 0 1px 3px rgba(0,0,0,0.8); overflow-wrap: anywhere; }\n.k.off { background: #0b1220; border-color: #1e293b; } .k.rd { border-radius: 50%; } .k.dn { filter: brightness(2.1); transform: scale(0.94); }\n.k.sd { border-radius: 50%; }\n#msg { position: fixed; left: 50%; bottom: 14px; transform: translateX(-50%); padding: 8px 16px; border-radius: 20px; background: #0f172a; border: 2px solid #fde047; color: #fde047; font-weight: 800; opacity: 0; transition: opacity .2s; pointer-events: none; max-width: 90vw; } #msg.show { opacity: 1; }\n</style></head><body>\n<div id=\"top\"><b id=\"title\">Planner pad</b><span id=\"st\">Starting…</span><button type=\"button\" id=\"fs\" aria-label=\"Full screen\">⛶</button><button type=\"button\" id=\"cfg\" aria-label=\"Change the pad code\">⚙</button></div>\n<div id=\"login\" hidden><div style=\"font-size:1.3rem;font-weight:800\">Type the pad code</div><div style=\"color:#94a3b8;max-width:420px\">It is shown in the planner: MacroPads, then iPad pad (Relay on). Add this page to your Home Screen for full screen.</div><input id=\"code\" maxlength=\"10\" autocapitalize=\"characters\" autocomplete=\"off\" autocorrect=\"off\" spellcheck=\"false\" aria-label=\"Pad code\"><button type=\"button\" id=\"go\">Connect</button><div id=\"lerr\" style=\"color:#fca5a5;font-weight:700;min-height:1.2em\"></div></div>\n<div id=\"pad\" hidden></div><div id=\"msg\" role=\"status\"></div>\n<script>\n(function () {\n  'use strict';\n  var PRE = '__CODE__', code = '', lay = null, lastT = 0, timer = 0, busy = false, fails = 0, msgT = 0;\n  var $ = function (id) { return document.getElementById(id); };\n  function store(k, v) { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) {} return null; }\n  function call(name, args) {\n    return new Promise(function (res, rej) {\n      try { var r = window.google.script.run.withSuccessHandler(res).withFailureHandler(function (e) { rej(new Error((e && e.message) || String(e))); }); r[name].apply(r, args); } catch (e) { rej(e); }\n    });\n  }\n  function say(t, cls) { var s = $('st'); s.textContent = t; s.className = cls || ''; }\n  function flash(t) { var m = $('msg'); m.textContent = t; m.classList.add('show'); clearTimeout(msgT); msgT = setTimeout(function () { m.classList.remove('show'); }, 1200); }\n  function clean(c) { return String(c || '').replace(/[^A-Za-z0-9]/g, '').toUpperCase().slice(0, 10); }\n  function mkKey(label, col, key, cls) {\n    var b = document.createElement('div'); b.className = 'k' + (cls ? ' ' + cls : '') + (col ? '' : ' off'); b.setAttribute('role', 'button'); b.setAttribute('aria-label', label || key);\n    if (col) b.style.setProperty('--c', '#' + col); b.textContent = label || '';\n    b.addEventListener('pointerdown', function (e) { e.preventDefault(); b.classList.add('dn'); push(key); });\n    var up = function () { b.classList.remove('dn'); };\n    b.addEventListener('pointerup', up); b.addEventListener('pointercancel', up); b.addEventListener('pointerleave', up);\n    return b;\n  }\n  function draw() {\n    var p = $('pad'); p.innerHTML = ''; if (!lay) return; $('title').textContent = lay.title || 'Planner pad';\n    if (lay.mode === 'grid' && lay.g) {\n      p.style.gridTemplateColumns = 'repeat(' + lay.g.cols + ',minmax(0,1fr))'; p.style.gridTemplateRows = 'repeat(' + lay.g.rows + ',minmax(0,1fr))';\n      lay.g.cells.forEach(function (c, i) { p.appendChild(mkKey(c.l, c.c === '000000' ? '' : c.c, 'g:' + i)); });\n    } else if (lay.lp) {\n      p.style.gridTemplateColumns = 'repeat(9,minmax(0,1fr))'; p.style.gridTemplateRows = 'repeat(9,minmax(0,1fr))';\n      var P = lay.lp.p || {}, L = lay.lp.l || {}, B = lay.lp.b || {}, c, r;\n      for (c = 1; c <= 8; c++) p.appendChild(mkKey(L[90 + c], B[90 + c], 'c:' + (90 + c), 'rd'));\n      p.appendChild(document.createElement('div'));\n      for (r = 8; r >= 1; r--) {\n        for (c = 1; c <= 8; c++) p.appendChild(mkKey(L[r * 10 + c], P[r * 10 + c], 'n:' + (r * 10 + c)));\n        p.appendChild(mkKey(L[r * 10 + 9], B[r * 10 + 9], 'c:' + (r * 10 + 9), 'sd'));\n      }\n    }\n  }\n  function push(key) {\n    if (!code) return;\n    call('padPush', [code, key, 1]).then(function (j) { if (j && j.ok) say('Sent ✓', 'ok'); else { say((j && j.error) || 'Not sent', 'bad'); flash('Not sent'); } }, function (e) { say('Not sent: ' + e.message, 'bad'); flash('Not sent'); });\n  }\n  function load() {\n    clearTimeout(timer); if (!code) return;\n    if (busy || document.hidden) { timer = setTimeout(load, 3000); return; }\n    busy = true;\n    call('padLayout', [code]).then(function (j) {\n      busy = false;\n      if (j && j.ok) { fails = 0; var o = null; try { o = JSON.parse(j.text); } catch (e) {} if (o && o.t !== lastT) { lastT = o.t; lay = o; draw(); } $('login').hidden = true; $('pad').hidden = false; say('Connected', 'ok'); }\n      else { fails++; say((j && j.error) || 'Not connected', 'bad'); if (fails > 2 && !lay) { showLogin((j && j.error) || ''); } }\n      timer = setTimeout(load, fails ? 8000 : 5000);\n    }, function (e) { busy = false; fails++; say('No connection: ' + e.message, 'bad'); timer = setTimeout(load, 8000); });\n  }\n  function showLogin(err) { $('login').hidden = false; $('pad').hidden = true; $('lerr').textContent = err || ''; }\n  function start(c) { code = clean(c); if (!code) { showLogin(''); return; } store('padcode', code); lastT = 0; fails = 0; say('Connecting…'); load(); }\n  $('go').addEventListener('click', function () { start($('code').value); });\n  $('code').addEventListener('keydown', function (e) { if (e.key === 'Enter') start($('code').value); });\n  $('cfg').addEventListener('click', function () { code = ''; clearTimeout(timer); lay = null; showLogin(''); $('code').value = ''; });\n  $('fs').addEventListener('click', function () { try { var d = document.documentElement; (d.requestFullscreen || d.webkitRequestFullscreen).call(d); } catch (e) { flash('Add this page to the Home Screen for full screen'); } });\n  document.addEventListener('visibilitychange', function () { if (!document.hidden) load(); });\n  window.__pad = { start: start, state: function () { return { code: code, mode: lay && lay.mode, n: $('pad').children.length }; } };\n  start(PRE || store('padcode') || '');\n})();\n</script></body></html>\n";
function pcode_(c) { return String(c == null ? '' : c).replace(/[^A-Za-z0-9]/g, '').toUpperCase().slice(0, 10); }
function padput_(b) {
  var c = pcode_(b.c); if (!c) return { ok: false, error: 'No pad code' };
  var t = String(b.text == null ? '' : b.text); if (t.length > 90000) return { ok: false, error: 'The pad layout is too big' };
  CacheService.getScriptCache().put('padL_' + c, t, PAD_TTL);
  return { ok: true };
}
function padlayout_(c) {
  c = pcode_(c); var t = c ? CacheService.getScriptCache().get('padL_' + c) : null;
  return t ? { ok: true, text: t } : { ok: false, error: 'This pad code is not active. In the planner open MacroPads, choose iPad pad and switch Relay on.' };
}
function padpush_(c, k, d) {
  c = pcode_(c); var ch = CacheService.getScriptCache();
  if (!c || !ch.get('padL_' + c)) return { ok: false, error: 'This pad code is not active. In the planner open MacroPads, choose iPad pad and switch Relay on.' };
  var lock = LockService.getScriptLock();
  try { lock.waitLock(8000); } catch (x) { return { ok: false, error: 'Busy: try again' }; }
  try {
    var q = JSON.parse(ch.get('padQ_' + c) || '{"s":0,"ev":[]}');
    q.s++; q.ev.push({ s: q.s, k: String(k).replace(/[^a-z0-9:]/gi, '').slice(0, 12), d: d ? 1 : 0, t: Date.now() });
    if (q.ev.length > 40) q.ev = q.ev.slice(-40);
    ch.put('padQ_' + c, JSON.stringify(q), PAD_TTL);
    return { ok: true, s: q.s };
  } finally { lock.releaseLock(); }
}
function padpoll_(c, after) {
  c = pcode_(c); var q = JSON.parse(CacheService.getScriptCache().get('padQ_' + c) || '{"s":0,"ev":[]}'); after = Number(after);
  if (!(after >= 0)) return { ok: true, s: q.s, ev: [] };                       // the first poll only learns where the queue is up to
  if (after > q.s) return { ok: true, s: q.s, ev: [], reset: true };            // the cache was emptied: start counting again
  return { ok: true, s: q.s, ev: q.ev.filter(function (e) { return e.s > after; }) };
}
// what the iPad page calls (google.script.run cannot reach functions whose names end in an underscore)
function padLayout(c) { return padlayout_(c); }
function padPush(c, k, d) { return padpush_(c, k, d); }
function padPage_(p) {
  var h = String(PAD_HTML || '<p>The pad page is missing from this script. Paste the whole script again.</p>').replace('__CODE__', pcode_(p.c));
  var o = HtmlService.createHtmlOutput(h).setTitle('Planner pad').setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
  try { o.addMetaTag('viewport', 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no'); } catch (e) {}
  try { o.addMetaTag('apple-mobile-web-app-capable', 'yes'); } catch (e) {}
  return o;
}

// ---- version 7: the IPAD GROUPS relay. Up to 15 iPads open  <web app address>?a=ipad , type the 4-digit PIN shown in the planner and join.
//      The planner publishes what the iPads should show (a question, the groups, the music pad); the iPads send back answers and music presses.
//      Everything waits in the script cache for a few hours (nothing goes to Drive). The PIN is the password and only works while the planner has iPad groups switched on.
var G_TTL = 21600, G_MAX = 15, G_EV = 160, G_MEV = 60;
var IPAD_HTML = "<!doctype html>\n<html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no,viewport-fit=cover\"><meta name=\"apple-mobile-web-app-capable\" content=\"yes\"><title>Class iPad</title>\n<style>\n:root { color-scheme: dark; --g: #94a3b8; }\n* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }\nhtml, body { margin: 0; height: 100%; background: #020617; color: #e2e8f0; font-family: -apple-system, 'Segoe UI', system-ui, sans-serif; overflow: hidden; overscroll-behavior: none; touch-action: manipulation; -webkit-user-select: none; user-select: none; }\nbody { display: flex; flex-direction: column; height: 100vh; height: 100dvh; padding: env(safe-area-inset-top) env(safe-area-inset-right) env(safe-area-inset-bottom) env(safe-area-inset-left); }\n#top { flex: 0 0 auto; display: flex; align-items: center; gap: 10px; padding: 8px 14px; background: #0b1220; border-bottom: 2px solid #1e293b; font-size: 1rem; min-height: 52px; }\n#ttl { font-size: 1.05rem; color: #fde047; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 38vw; }\n#grp { flex: 1; display: flex; align-items: center; gap: 10px; min-width: 0; }\n.badge { display: inline-flex; align-items: center; gap: 8px; padding: 6px 16px; border-radius: 999px; font-weight: 900; font-size: 1.25rem; color: #fff; text-shadow: 0 1px 3px rgba(0,0,0,0.55); border: 3px solid rgba(255,255,255,0.7); white-space: nowrap; }\n.pts { font-weight: 900; font-size: 1.1rem; color: #fde047; white-space: nowrap; }\n#st { color: var(--g); font-weight: 700; font-size: 0.8rem; text-align: right; white-space: nowrap; }\n#st.ok { color: #86efac; } #st.bad { color: #fca5a5; }\n#top button { width: 44px; height: 38px; border-radius: 10px; border: 1px solid #475569; background: #1e293b; color: #fff; font-size: 1.1rem; }\n[hidden] { display: none !important; }\n#join { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 16px; padding: 24px; text-align: center; }\n#join h1 { margin: 0; font-size: 1.8rem; color: #fde047; }\n#join p { margin: 0; color: var(--g); max-width: 460px; }\n#join input { width: min(88vw, 360px); font-size: 2.2rem; letter-spacing: 0.4em; text-align: center; padding: 12px; border-radius: 14px; border: 3px solid #fde047; background: #0f172a; color: #fde047; -webkit-user-select: text; user-select: text; }\n#join input#nm { font-size: 1.2rem; letter-spacing: 0; border-color: #475569; color: #e2e8f0; }\n#join button { padding: 14px 40px; border-radius: 14px; border: 0; background: #15803d; color: #fff; font-size: 1.3rem; font-weight: 800; }\n#jerr { color: #fca5a5; font-weight: 700; min-height: 1.4em; }\n#main { flex: 1; min-height: 0; display: flex; flex-direction: column; }\n.pane { flex: 1; min-height: 0; display: flex; flex-direction: column; padding: 14px 18px; gap: 14px; }\n#wait { align-items: center; justify-content: center; text-align: center; }\n#wait .big { font-size: 2.2rem; font-weight: 900; color: #fff; } #wait .sm { color: var(--g); font-size: 1.1rem; }\n#qt { font-size: clamp(1.4rem, 4vw, 2.6rem); font-weight: 800; line-height: 1.25; color: #fff; overflow: auto; flex: 0 1 auto; max-height: 38%; -webkit-user-select: text; user-select: text; }\n#tmw { height: 10px; border-radius: 6px; background: #1e293b; overflow: hidden; flex: 0 0 auto; } #tmb { height: 100%; width: 100%; background: #22c55e; transition: width 0.25s linear, background 0.3s; }\n#tmt { text-align: right; font-weight: 800; color: var(--g); font-size: 0.95rem; margin-top: -8px; }\n#opts { flex: 1; min-height: 0; display: grid; gap: 12px; grid-template-columns: 1fr 1fr; grid-auto-rows: minmax(0, 1fr); }\n#opts.tf { grid-template-columns: 1fr 1fr; grid-auto-rows: 1fr; }\n.opt { border-radius: 18px; border: 4px solid rgba(255,255,255,0.25); color: #fff; font-weight: 900; font-size: clamp(1.4rem, 3.6vw, 2.6rem); display: flex; align-items: center; justify-content: center; gap: 14px; padding: 8px 14px; text-align: left; font-family: inherit; min-height: 64px; }\n.opt small { font-size: 0.55em; font-weight: 700; opacity: 0.9; display: block; }\n.opt.on { outline: 6px solid #fff; outline-offset: 2px; filter: brightness(1.25); }\n.opt:disabled { opacity: 0.55; }\n#txt { display: flex; gap: 10px; flex: 0 0 auto; flex-wrap: wrap; }\n#txt input { flex: 1; min-width: 200px; font-size: 1.8rem; padding: 14px; border-radius: 14px; border: 3px solid #38bdf8; background: #0f172a; color: #fff; -webkit-user-select: text; user-select: text; }\n#txt button { padding: 14px 34px; border-radius: 14px; border: 0; background: #1d4ed8; color: #fff; font-size: 1.4rem; font-weight: 800; }\n#sent { min-height: 1.6em; font-size: 1.3rem; font-weight: 800; color: #86efac; text-align: center; } #sent.bad { color: #fca5a5; }\n#res { align-items: center; justify-content: center; text-align: center; }\n#res .big { font-size: clamp(2rem, 7vw, 4.5rem); font-weight: 900; } #res .ok { color: #4ade80; } #res .no { color: #fca5a5; }\n#res .mid { font-size: 1.6rem; color: #fde047; font-weight: 800; } #res .sm { color: var(--g); font-size: 1.15rem; }\n#board { display: flex; flex-direction: column; gap: 6px; width: min(90vw, 520px); }\n.brow { display: flex; align-items: center; gap: 10px; padding: 6px 12px; border-radius: 10px; background: #111c33; font-weight: 800; } .brow.me { outline: 3px solid #fde047; } .brow i { width: 18px; height: 18px; border-radius: 50%; display: inline-block; } .brow b { margin-left: auto; color: #fde047; }\n#mus { align-items: stretch; }\n#pads { flex: 1; min-height: 0; display: grid; grid-template-columns: repeat(4, 1fr); grid-template-rows: repeat(4, 1fr); gap: 12px; }\n.pad { border-radius: 18px; border: 4px solid rgba(255,255,255,0.28); background: linear-gradient(rgba(0,0,0,0.25), rgba(0,0,0,0.25)), var(--pc, #1e293b); color: #fff; font-weight: 900; font-size: clamp(1rem, 3vw, 2rem); display: flex; align-items: center; justify-content: center; text-shadow: 0 2px 4px rgba(0,0,0,0.6); touch-action: none; }\n.pad.hit { filter: brightness(2); transform: scale(0.95); border-color: #fff; }\n#snd { position: fixed; inset: 0; z-index: 9; display: flex; align-items: center; justify-content: center; background: rgba(2,6,23,0.8); font-size: 2rem; font-weight: 900; color: #fde047; text-align: center; padding: 20px; }\n</style></head><body>\n<div id=\"top\"><b id=\"ttl\">Class iPad</b><div id=\"grp\"></div><span id=\"st\">Starting…</span><button type=\"button\" id=\"fs\" aria-label=\"Full screen\">⛶</button><button type=\"button\" id=\"out\" aria-label=\"Leave\">⎋</button></div>\n<div id=\"join\" hidden><h1>Join the class</h1><p>Type the 4-digit PIN your teacher shows on the board.</p><input id=\"pin\" inputmode=\"numeric\" pattern=\"[0-9]*\" maxlength=\"6\" autocomplete=\"off\" placeholder=\"PIN\" aria-label=\"PIN\"><input id=\"nm\" type=\"text\" maxlength=\"24\" autocomplete=\"off\" placeholder=\"Name this iPad (optional)\" aria-label=\"Name this iPad\"><div id=\"jerr\" role=\"alert\"></div><button type=\"button\" id=\"go\">Join</button></div>\n<div id=\"main\" hidden>\n  <div id=\"wait\" class=\"pane\"><div class=\"big\" id=\"wbig\">Connected</div><div class=\"sm\" id=\"wsm\">Waiting for your teacher…</div></div>\n  <div id=\"q\" class=\"pane\" hidden><div id=\"qt\"></div><div id=\"tmw\" hidden><div id=\"tmb\"></div></div><div id=\"tmt\" hidden></div><div id=\"opts\"></div><div id=\"txt\" hidden><input id=\"ti\" autocomplete=\"off\" autocapitalize=\"sentences\" aria-label=\"Your answer\"><button type=\"button\" id=\"ts\">Send</button></div><div id=\"sent\" role=\"status\"></div></div>\n  <div id=\"res\" class=\"pane\" hidden></div>\n  <div id=\"mus\" class=\"pane\" hidden><div id=\"pads\"></div></div>\n</div>\n<div id=\"snd\" hidden>Tap to turn the sound on</div>\n<script>/* ================= SYNTH + TUNE NOTATION (Round 23) =================\n   One small synthesiser used by the planner (Music and tunes) and by the iPad page, so a tune sounds the same on both.\n   Nothing is sampled: every sound is made from oscillators and noise.\n   Notation (one line per track; // starts a comment; # is a sharp):\n       bpm 120\n       keys:  C4 E4 G4 C5/2 -/2 [C4 E4 G4]*2        a note is its name and octave; /2 is half as long, *2 twice as long; - is a rest; [ ] is a chord\n       drums: kick - snare - kick kick snare hat\n   Instruments: keys bell pluck synth organ marimba bass pad brass chime flute beep.  Drums: kick snare hat ohat clap rim tom1 tom2 tom3 crash ride cow shaker clave conga zap. */\n(function (G) {\n  'use strict';\n  if (G.HudSynth) return;\n  const NOTE = ['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B'];\n  const FLAT = { DB: 'C#', EB: 'D#', GB: 'F#', AB: 'G#', BB: 'A#' };\n  const INSTS = { keys: 'Electric piano', bell: 'Bell', pluck: 'Pluck', synth: 'Synth lead', organ: 'Organ', marimba: 'Marimba', bass: 'Bass', pad: 'Soft pad', brass: 'Brass', chime: 'Chime', flute: 'Flute', beep: 'Retro beep' };\n  const DRUMS = ['kick', 'snare', 'hat', 'ohat', 'clap', 'rim', 'tom1', 'tom2', 'tom3', 'crash', 'ride', 'cow', 'shaker', 'clave', 'conga', 'zap'];\n  const clamp = (v, a, b) => Math.max(a, Math.min(b, v));\n  const isDrum = (n) => DRUMS.indexOf(String(n)) >= 0;\n  function midiOf(s) {\n    const m = /^([A-Ga-g])([#b]?)(-?\\d)?$/.exec(String(s == null ? '' : s).trim()); if (!m) return NaN;\n    let n = m[1].toUpperCase() + m[2];\n    if (m[2] === 'b') n = FLAT[(m[1] + 'B').toUpperCase()] || m[1].toUpperCase();\n    const i = NOTE.indexOf(n); if (i < 0) return NaN;\n    const o = m[3] == null ? 4 : parseInt(m[3], 10); return (o + 1) * 12 + i;\n  }\n  const hz = (m) => 440 * Math.pow(2, (m - 69) / 12);\n  const nameOf = (m) => NOTE[((m % 12) + 12) % 12] + (Math.floor(m / 12) - 1);\n\n  // ---------------------------------------------------------------- notation\n  function parse(text) {\n    let bpm = 120; const tracks = [], bad = []; let beats = 0;\n    String(text == null ? '' : text).split(/\\r?\\n/).forEach((raw) => {\n      const l = raw.replace(/\\/\\/.*$/, '').trim(); if (!l) return;\n      let m = /^bpm\\s*[=:]?\\s*(\\d+(?:\\.\\d+)?)\\s*$/i.exec(l); if (m) { bpm = clamp(+m[1], 30, 320); return; }\n      let inst = 'keys', body = l;\n      m = /^([a-z]+)\\s*:\\s*(.*)$/i.exec(l);\n      if (m) { const w = m[1].toLowerCase(); if (/^(drums?|kit)$/.test(w)) { inst = 'drums'; body = m[2]; } else if (INSTS[w]) { inst = w; body = m[2]; } else { bad.push(m[1] + ':'); body = m[2]; } }\n      const toks = body.match(/\\[[^\\]]*\\](?:[\\/*][\\d.]+)?|[^\\s\\[\\]]+/g) || [];\n      let t = 0; const ev = [];\n      toks.forEach((tk) => {\n        let names, suf = '';\n        const cm = /^\\[([^\\]]*)\\]((?:[\\/*][\\d.]+)?)$/.exec(tk);\n        if (cm) { names = cm[1].trim().split(/\\s+/).filter(Boolean); suf = cm[2]; }\n        else { const sm = /^(.*?)((?:[\\/*][\\d.]+)?)$/.exec(tk); names = [sm[1]]; suf = sm[2]; }\n        let d = 1; if (suf) { const n = parseFloat(suf.slice(1)); if (n > 0) d = suf[0] === '/' ? 1 / n : n; }\n        d = clamp(d, 1 / 32, 64);\n        if (names.length === 1 && /^[-_rR.]$/.test(names[0])) { t += d; return; }\n        names.forEach((nm) => {\n          const dn = nm.toLowerCase();\n          if (isDrum(dn)) ev.push({ t, d, k: 'd', n: dn });\n          else { const mm = midiOf(nm); if (isNaN(mm)) bad.push(nm); else ev.push({ t, d, k: 'n', m: mm }); }\n        });\n        t += d;\n      });\n      if (ev.length || t) { tracks.push({ inst, ev, beats: t }); beats = Math.max(beats, t); }\n    });\n    return { bpm, tracks, beats, bad, secs: beats * 60 / bpm };\n  }\n\n  // ---------------------------------------------------------------- the voices\n  function Kit(getCtx, getOut) {\n    const K = {};\n    const nbuf = (ac) => {\n      if (ac.__hudNb) return ac.__hudNb;\n      const b = ac.createBuffer(1, Math.floor(ac.sampleRate * 1.5), ac.sampleRate), a = b.getChannelData(0);\n      let s = 12345; for (let i = 0; i < a.length; i++) { s = (s * 1103515245 + 12345) & 0x7fffffff; a[i] = (s / 0x3fffffff) - 1; }\n      ac.__hudNb = b; return b;\n    };\n    const env = (p, t, peak, a, dec, sus, hold, rel) => {\n      peak = Math.max(0.0003, peak); const sl = Math.max(0.0002, peak * sus), on = t + Math.max(a + dec, hold);\n      p.setValueAtTime(0.0001, t); p.exponentialRampToValueAtTime(peak, t + a); p.exponentialRampToValueAtTime(sl, t + a + dec);\n      p.setValueAtTime(sl, on); p.exponentialRampToValueAtTime(0.0001, on + rel); return on + rel;\n    };\n    const decay = (p, t, peak, a, len) => { peak = Math.max(0.0003, peak); p.setValueAtTime(0.0001, t); p.exponentialRampToValueAtTime(peak, t + a); p.exponentialRampToValueAtTime(0.0001, t + a + len); return t + a + len; };\n    const osc = (ac, type, f, t, end, dest, detune) => { const o = ac.createOscillator(); o.type = type; o.frequency.setValueAtTime(f, t); if (detune) o.detune.value = detune; o.connect(dest); o.start(t); o.stop(end + 0.05); return o; };\n    const gain = (ac, dest) => { const g = ac.createGain(); g.connect(dest); return g; };\n    const filt = (ac, type, f, q, dest) => { const x = ac.createBiquadFilter(); x.type = type; x.frequency.value = f; x.Q.value = q || 0.7; x.connect(dest); return x; };\n    const noise = (ac, t, end, dest, off) => { const s = ac.createBufferSource(); s.buffer = nbuf(ac); s.loop = true; s.connect(dest); s.start(t, off || 0); s.stop(end + 0.05); return s; };\n\n    // note(inst, midi, at, durSeconds, velocity 0..1, bus)\n    K.note = function (inst, m, at, dur, vel, bus) {\n      const ac = getCtx(); if (!ac) return; bus = bus || getOut(); const f = hz(m), v = clamp(vel == null ? 0.8 : vel, 0.05, 1) * 0.42, t = Math.max(at, ac.currentTime); dur = Math.max(0.06, dur || 0.4);\n      let g, end, lp;\n      switch (inst) {\n        case 'bell': {\n          g = gain(ac, bus); const L = Math.min(3, 1.4 + 20 / f * 10); end = decay(g.gain, t, v, 0.002, L);\n          [[1, 1], [2.76, 0.5], [5.4, 0.3], [8.93, 0.15]].forEach((p) => { const gg = gain(ac, g); gg.gain.value = p[1]; osc(ac, 'sine', f * p[0], t, end, gg); }); break;\n        }\n        case 'chime': {\n          g = gain(ac, bus); end = decay(g.gain, t, v * 0.85, 0.002, clamp(dur * 2 + 0.6, 0.7, 2.4));\n          [[1, 1], [3, 0.35], [6.02, 0.2]].forEach((p) => { const gg = gain(ac, g); gg.gain.value = p[1]; osc(ac, 'sine', f * p[0], t, end, gg); }); break;\n        }\n        case 'pluck': {\n          g = gain(ac, bus); end = decay(g.gain, t, v, 0.003, clamp(dur + 0.25, 0.3, 1.1)); lp = filt(ac, 'lowpass', 5000, 1, g);\n          lp.frequency.setValueAtTime(Math.min(9000, f * 9), t); lp.frequency.exponentialRampToValueAtTime(Math.max(200, f * 1.5), t + 0.35);\n          osc(ac, 'sawtooth', f, t, end, lp); osc(ac, 'sawtooth', f, t, end, lp, 7); break;\n        }\n        case 'marimba': {\n          g = gain(ac, bus); end = decay(g.gain, t, v * 1.2, 0.002, clamp(dur * 0.8 + 0.18, 0.2, 0.6));\n          osc(ac, 'sine', f, t, end, g); const g4 = gain(ac, g); g4.gain.setValueAtTime(0.4, t); g4.gain.exponentialRampToValueAtTime(0.001, t + 0.08); osc(ac, 'sine', f * 3.9, t, end, g4); break;\n        }\n        case 'organ': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 0.8, 0.012, 0.03, 0.9, dur, 0.06);\n          [[1, 1], [2, 0.7], [3, 0.45], [4, 0.3], [6, 0.18]].forEach((p) => { const gg = gain(ac, g); gg.gain.value = p[1] * 0.5; osc(ac, 'sine', f * p[0], t, end, gg); }); break;\n        }\n        case 'bass': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 1.3, 0.008, 0.12, 0.6, dur, 0.1); lp = filt(ac, 'lowpass', 700, 0.9, g);\n          lp.frequency.setValueAtTime(1400, t); lp.frequency.exponentialRampToValueAtTime(380, t + 0.18);\n          osc(ac, 'sawtooth', f, t, end, lp); osc(ac, 'sine', f / 2, t, end, lp); break;\n        }\n        case 'pad': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 0.7, Math.min(0.18, dur * 0.4), 0.2, 0.8, dur, 0.4); lp = filt(ac, 'lowpass', 1700, 0.6, g);\n          [-9, 0, 9].forEach((c) => osc(ac, 'triangle', f, t, end, lp, c)); osc(ac, 'sine', f / 2, t, end, lp); break;\n        }\n        case 'brass': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 0.9, 0.035, 0.1, 0.8, dur, 0.1); lp = filt(ac, 'lowpass', 900, 0.8, g);\n          lp.frequency.setValueAtTime(500, t); lp.frequency.exponentialRampToValueAtTime(3200, t + 0.12); lp.frequency.exponentialRampToValueAtTime(1800, t + Math.max(0.3, dur));\n          osc(ac, 'sawtooth', f, t, end, lp, -5); osc(ac, 'sawtooth', f, t, end, lp, 5); break;\n        }\n        case 'flute': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 0.9, 0.05, 0.08, 0.85, dur, 0.12);\n          const o = osc(ac, 'sine', f, t, end, g); const lfo = ac.createOscillator(), lg = ac.createGain(); lfo.frequency.value = 5.2; lg.gain.value = f * 0.006; lfo.connect(lg); lg.connect(o.frequency); lfo.start(t); lfo.stop(end + 0.05);\n          const g2 = gain(ac, g); g2.gain.value = 0.18; osc(ac, 'sine', f * 2, t, end, g2);\n          const bp = filt(ac, 'bandpass', f * 2, 2, g); const gn = gain(ac, bp); gn.gain.value = 0.05; noise(ac, t, end, gn); break;\n        }\n        case 'synth': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 0.8, 0.01, 0.15, 0.55, dur, 0.14); lp = filt(ac, 'lowpass', 2400, 2, g);\n          lp.frequency.setValueAtTime(5000, t); lp.frequency.exponentialRampToValueAtTime(1800, t + 0.25);\n          osc(ac, 'sawtooth', f, t, end, lp, -7); osc(ac, 'sawtooth', f, t, end, lp, 7); break;\n        }\n        case 'beep': {\n          g = gain(ac, bus); end = env(g.gain, t, v * 0.7, 0.003, 0.02, 0.9, dur, 0.03); lp = filt(ac, 'lowpass', 3600, 0.7, g); osc(ac, 'square', f, t, end, lp); break;\n        }\n        default: {                                                                                                  // keys: an electric piano\n          g = gain(ac, bus); end = decay(g.gain, t, v, 0.004, clamp(dur * 1.6 + 0.25, 0.45, 1.8));\n          osc(ac, 'sine', f, t, end, g); const g2 = gain(ac, g); g2.gain.setValueAtTime(0.35, t); g2.gain.exponentialRampToValueAtTime(0.01, t + Math.min(0.6, dur + 0.2)); osc(ac, 'triangle', f * 2, t, end, g2);\n          const g3 = gain(ac, g); g3.gain.setValueAtTime(0.22, t); g3.gain.exponentialRampToValueAtTime(0.001, t + 0.09); osc(ac, 'sine', f * 7, t, end, g3);\n        }\n      }\n    };\n\n    // drum(name, at, velocity, bus)\n    K.drum = function (name, at, vel, bus) {\n      const ac = getCtx(); if (!ac) return; bus = bus || getOut(); const v = clamp(vel == null ? 0.9 : vel, 0.05, 1), t = Math.max(at, ac.currentTime);\n      const hit = (len, peak, a) => { const g = gain(ac, bus); decay(g.gain, t, peak * v, a || 0.001, len); return g; };\n      const sweep = (type, f0, f1, len, peak) => { const g = hit(len, peak); const o = osc(ac, type, f0, t, t + len + 0.02, g); o.frequency.exponentialRampToValueAtTime(Math.max(20, f1), t + len); return g; };\n      const nz = (type, f, q, len, peak, a, off) => { const g = hit(len, peak, a); const x = filt(ac, type, f, q, g); noise(ac, t, t + len + 0.02, x, off); return g; };\n      switch (name) {\n        case 'kick': sweep('sine', 160, 45, 0.45, 0.85); nz('lowpass', 120, 0.7, 0.05, 0.3, 0.001); break;\n        case 'snare': nz('bandpass', 1900, 0.8, 0.2, 0.75); sweep('triangle', 210, 150, 0.12, 0.55); break;\n        case 'hat': nz('highpass', 7500, 0.7, 0.055, 0.5); break;\n        case 'ohat': nz('highpass', 7000, 0.7, 0.32, 0.45); break;\n        case 'clap': [0, 0.011, 0.023].forEach((d, i) => { const g = gain(ac, bus); decay(g.gain, t + d, 0.6 * v, 0.001, i === 2 ? 0.17 : 0.025); const x = filt(ac, 'bandpass', 1500, 1.1, g); noise(ac, t + d, t + d + 0.2, x, d * 5); }); break;\n        case 'rim': sweep('triangle', 900, 700, 0.05, 0.6); nz('bandpass', 3500, 1, 0.025, 0.4); break;\n        case 'tom1': sweep('sine', 240, 120, 0.32, 0.9); break;\n        case 'tom2': sweep('sine', 180, 90, 0.38, 0.9); break;\n        case 'tom3': sweep('sine', 130, 65, 0.45, 0.95); break;\n        case 'crash': nz('highpass', 5200, 0.6, 1.3, 0.55, 0.002); break;\n        case 'ride': nz('highpass', 8500, 0.8, 0.55, 0.3, 0.002); { const g = hit(0.7, 0.25); [5400, 6700].forEach((f) => osc(ac, 'sine', f, t, t + 0.75, g)); } break;\n        case 'cow': { const g = hit(0.28, 0.5); const bp = filt(ac, 'bandpass', 760, 1.5, g); osc(ac, 'square', 540, t, t + 0.3, bp); osc(ac, 'square', 810, t, t + 0.3, bp); } break;\n        case 'shaker': nz('bandpass', 6200, 1.2, 0.08, 0.45, 0.02); break;\n        case 'clave': sweep('sine', 2600, 2400, 0.07, 0.7); break;\n        case 'conga': sweep('sine', 340, 270, 0.22, 0.85); nz('bandpass', 1200, 1, 0.02, 0.2); break;\n        case 'zap': { const g = hit(0.28, 0.5); const o = osc(ac, 'sawtooth', 1800, t, t + 0.3, g); o.frequency.exponentialRampToValueAtTime(110, t + 0.26); } break;\n        default: sweep('sine', 200, 80, 0.2, 0.8);\n      }\n    };\n\n    // play(tune text or parsed model, { at, vol, rate, bus, onEnd }) -> { stop, secs }\n    K.play = function (tune, o) {\n      o = o || {}; const ac = getCtx(); if (!ac) return { stop() {}, secs: 0 };\n      const T = typeof tune === 'string' ? parse(tune) : tune, out = getOut(), bus = ac.createGain();\n      bus.gain.value = clamp((o.vol == null ? 1 : o.vol) * 0.45, 0, 2); bus.connect(o.bus || out);\n      const spb = 60 / (T.bpm * (o.rate || 1)), t0 = Math.max(o.at || 0, ac.currentTime) + 0.04; let last = t0;\n      T.tracks.forEach((tr) => {\n        tr.ev.forEach((e) => {\n          const at = t0 + e.t * spb, dur = e.d * spb;\n          if (e.k === 'd') K.drum(e.n, at, 0.9, bus); else K.note(tr.inst === 'drums' ? 'keys' : tr.inst, e.m, at, dur * 0.95, 0.8, bus);\n          last = Math.max(last, at + Math.min(dur + 0.6, 3));\n        });\n      });\n      const secs = last - t0; let stopped = false, tm = 0;\n      const h = {\n        secs, stop() { if (stopped) return; stopped = true; clearTimeout(tm); try { bus.gain.cancelScheduledValues(ac.currentTime); bus.gain.setTargetAtTime(0, ac.currentTime, 0.03); } catch (e) {} setTimeout(() => { try { bus.disconnect(); } catch (e) {} }, 400); },\n        done: false\n      };\n      if (o.onEnd) tm = setTimeout(() => { if (!stopped) { h.done = true; o.onEnd(); } }, (secs + 0.1) * 1000);\n      return h;\n    };\n    return K;\n  }\n\n  // ---------------------------------------------------------------- the 4 x 4 pad: what each pad plays (reading order, top left to bottom right)\n  const SCALES = { pent: [0, 2, 4, 7, 9], major: [0, 2, 4, 5, 7, 9, 11], minor: [0, 2, 3, 5, 7, 8, 10], blues: [0, 3, 5, 6, 7, 10], chrom: [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11] };\n  const SCALE_NAMES = { pent: 'Pentatonic (always sounds good)', major: 'Major', minor: 'Minor', blues: 'Blues', chrom: 'Every note' };\n  const DRUM_LABEL = { kick: 'Kick', snare: 'Snare', hat: 'Hi-hat', ohat: 'Open hat', clap: 'Clap', rim: 'Rim', tom1: 'Tom 1', tom2: 'Tom 2', tom3: 'Tom 3', crash: 'Crash', ride: 'Ride', cow: 'Cowbell', shaker: 'Shaker', clave: 'Clave', conga: 'Conga', zap: 'Zap' };\n  const DRUM_ORDER = ['kick', 'snare', 'hat', 'ohat', 'clap', 'rim', 'tom1', 'tom2', 'tom3', 'crash', 'ride', 'cow', 'shaker', 'clave', 'conga', 'zap'];\n  function scaleNotes(cfg, n) {\n    const sc = SCALES[cfg.scale] || SCALES.pent, root = Math.max(0, NOTE.indexOf(cfg.root || 'C')), base = ((cfg.oct == null ? 4 : cfg.oct) + 1) * 12 + root, out = [];\n    for (let i = 0; i < n; i++) out.push(clamp(base + 12 * Math.floor(i / sc.length) + sc[i % sc.length], 21, 108));\n    return out;\n  }\n  function padLayout(cfg) {\n    cfg = cfg || {}; const mode = cfg.mode || 'mix', out = [];\n    const nt = (m) => ({ k: 'n', m, label: NOTE[m % 12] + (Math.floor(m / 12) - 1), hue: (m % 12) * 30 });\n    const dr = (n) => ({ k: 'd', n, label: DRUM_LABEL[n] || n, hue: 12 + (DRUM_ORDER.indexOf(n) * 17) % 60 });\n    if (mode === 'notes') { const n = scaleNotes(cfg, 16); for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) out.push(nt(n[(3 - r) * 4 + c])); }\n    else if (mode === 'drums') { for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) out.push(dr(DRUM_ORDER[(3 - r) * 4 + c])); }\n    else {\n      const n = scaleNotes(cfg, 8); for (let c = 0; c < 4; c++) out.push(nt(n[4 + c])); for (let c = 0; c < 4; c++) out.push(nt(n[c]));\n      ['tom1', 'tom2', 'crash', 'cow'].forEach((d) => out.push(dr(d))); ['kick', 'snare', 'hat', 'clap'].forEach((d) => out.push(dr(d)));\n    }\n    return out;\n  }\n  // play one pad definition now: opts { inst, vol, bus }\n  function hitPad(K, def, inst, bus) { const ac = null; void ac; if (def.k === 'd') K.drum(def.n, 0, 0.95, bus); else K.note(inst || 'keys', def.m, 0, 0.5, 0.85, bus); }\n  G.HudSynth = { midiOf, hz, nameOf, parse, Kit, INSTS, DRUMS, NOTE, isDrum, SCALES, SCALE_NAMES, DRUM_LABEL, DRUM_ORDER, scaleNotes, padLayout, hitPad };\n})(typeof window !== 'undefined' ? window : this);\n</script>\n<script>\n(function () {\n  'use strict';\n  var PRE = '__PIN__', pin = '', id = '', myName = '', S = null, ver = '0', me = null, timer = 0, busy = 0, fails = 0, recvAt = 0, lastQ = '', mine = {}, retry = 0;\n  var ac = null, kit = null, lastTune = -1, lastMusic = '', lastPress = 0, started = false;\n  var $ = function (i) { return document.getElementById(i); };\n  function store(k, v) { try { if (v === undefined) return localStorage.getItem(k); if (v === null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) {} return null; }\n  function call(fn, args) {\n    return new Promise(function (res, rej) {\n      try { var r = window.google.script.run.withSuccessHandler(res).withFailureHandler(function (e) { rej(new Error((e && e.message) || String(e))); }); r[fn].apply(r, args); } catch (e) { rej(e); }\n    });\n  }\n  function say(t, c) { var s = $('st'); s.textContent = t; s.className = c || ''; }\n  function rid() { var a = 'abcdefghjkmnpqrstuvwxyz23456789', s = 'i'; for (var i = 0; i < 9; i++) s += a[Math.floor(Math.random() * a.length)]; return s; }\n  function audio() {\n    try {\n      if (!ac) {\n        var AC = window.AudioContext || window.webkitAudioContext; if (!AC || !window.HudSynth) return null;\n        ac = new AC(); var g = ac.createGain(), c = ac.createDynamicsCompressor(); g.gain.value = 0.9; c.threshold.value = -10; c.ratio.value = 10; g.connect(c); c.connect(ac.destination);\n        kit = window.HudSynth.Kit(function () { return ac; }, function () { return g; });\n      }\n      if (ac.state === 'suspended') ac.resume();\n    } catch (e) { return null; }\n    return ac;\n  }\n  function myGroup() { if (!S || !S.groups) return null; for (var i = 0; i < S.groups.length; i++) if (S.groups[i].dev === id) return S.groups[i]; return null; }\n  function show(which) { ['wait', 'q', 'res', 'mus'].forEach(function (k) { $(k).hidden = k !== which; }); }\n\n  // ---------------------------------------------------------------- join and keep in step\n  function showJoin(err) { $('join').hidden = false; $('main').hidden = true; $('jerr').textContent = err || ''; $('grp').innerHTML = ''; clearTimeout(timer); say(''); }\n  function join(silent) {\n    var p = String($('pin').value || pin || PRE || '').replace(/[^0-9]/g, ''); if (!p) { $('jerr').textContent = 'Type the PIN'; return; }\n    audio(); myName = String($('nm').value || myName || '').trim(); pin = p; say('Joining…');\n    call('gJoin', [pin, myName, id, silent ? 1 : 0]).then(function (r) {\n      if (r && r.ok) {\n        me = r; id = r.id; store('ipad_pin', pin); store('ipad_id', id); store('ipad_nm', r.n); ver = r.v; fails = 0; $('join').hidden = true; $('main').hidden = false; say('Connected', 'ok');\n        try { apply(JSON.parse(r.text)); } catch (e) {} if (!started) { started = true; } schedule(1500);\n      } else { fails++; if (silent && !r.full && !r.kicked) { schedule(4000); say((r && r.error) || 'Reconnecting…', 'bad'); } else { showJoin((r && r.error) || 'Could not join'); if (!r || !r.full) { store('ipad_pin', null); pin = ''; } } }\n    }, function (e) { say('No connection: ' + e.message, 'bad'); if (!silent) $('jerr').textContent = 'Could not reach the school Google script. Check the Wi-Fi.'; schedule(5000, 1); });\n  }\n  function schedule(ms, rejoin) { clearTimeout(timer); timer = setTimeout(function () { poll(rejoin); }, ms + Math.floor(Math.random() * 400)); }\n  function poll(rejoin) {\n    if (!pin) return; if (document.hidden) { schedule(3000, rejoin); return; }\n    if (rejoin) { join(true); return; }\n    if (busy) { schedule(1000); return; } busy = 1;\n    call('gSync', [pin, id, ver]).then(function (r) {\n      busy = 0;\n      if (r && r.ok) { fails = 0; say('Connected', 'ok'); if (!r.same) { ver = r.v; try { apply(JSON.parse(r.text)); } catch (e) {} } }\n      else if (r && r.rejoin) { join(true); return; }\n      else if (r && r.kicked) { store('ipad_pin', null); pin = ''; showJoin(r.error); return; }\n      else { fails++; say((r && r.error) || 'Not connected', 'bad'); if (fails > 3) { showJoin((r && r.error) || ''); return; } }\n      schedule(S && S.mode === 'q' ? 1700 : 3200);\n    }, function (e) { busy = 0; fails++; say('No connection', 'bad'); schedule(Math.min(15000, 3000 * fails)); });\n  }\n  document.addEventListener('visibilitychange', function () { if (!document.hidden && pin) { clearTimeout(timer); poll(); } });\n\n  // ---------------------------------------------------------------- what to show\n  function apply(s) {\n    S = s || {}; recvAt = Date.now(); if (S.title) $('ttl').textContent = S.title;\n    var g = myGroup(), gh = $('grp');\n    gh.innerHTML = g ? '<span class=\"badge\" style=\"background:' + esc(g.c || '#334155') + '\">' + esc(g.n || 'Group ' + g.i) + '</span><span class=\"pts\">' + (g.pts != null ? g.pts + (g.pts === 1 ? ' point' : ' points') : '') + '</span>' : '<span class=\"pts\">' + esc(me ? me.n : '') + '</span>';\n    var ts = (S.tune && S.tune.text) ? S.tune.seq : 0; if (lastTune < 0) lastTune = ts; else if (ts && ts !== lastTune) { lastTune = ts; if (audio() && kit) kit.play(S.tune.text, { vol: 1 }); }   // the first state after joining only sets the baseline, so an old tune is not replayed\n    var mode = S.mode || 'wait';\n    if (mode === 'q' || mode === 'lock') showQ(mode === 'lock', g);\n    else if (mode === 'reveal') showRes(g);\n    else if (mode === 'music') showMusic();\n    else { show('wait'); $('wbig').textContent = g ? (g.n || 'Group ' + g.i) : 'Connected'; $('wsm').textContent = g ? (S.mem && g.m && g.m.length ? g.m.join(', ') : 'Waiting for the next question…') : 'Waiting for your teacher to give you a group…'; }\n    if (mode !== 'music') lastMusic = '';\n  }\n  function esc(t) { return String(t == null ? '' : t).replace(/[&<>\"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', \"'\": '&#39;' }[c]; }); }\n  var COLS = ['#dc2626', '#2563eb', '#16a34a', '#ca8a04'];\n  function showQ(locked, g) {\n    var q = S.q || {}; show('q');\n    if (q.id !== lastQ) { lastQ = q.id; mine[q.id] = mine[q.id] || ''; $('ti').value = ''; $('sent').textContent = ''; $('sent').className = ''; }\n    $('qt').textContent = q.text || '';\n    var opts = $('opts'), cur = mine[q.id] || '', dis = locked || !g || timeUp();\n    if (q.type === 'abcd' || q.type === 'tf') {\n      opts.hidden = false; $('txt').hidden = true; opts.className = q.type === 'tf' ? 'tf' : '';\n      var list = q.type === 'tf' ? [['True', 'True', '#16a34a'], ['False', 'False', '#dc2626']] : ['A', 'B', 'C', 'D'].map(function (L, i) { return [L, L, COLS[i]]; });\n      opts.innerHTML = list.map(function (o, i) { var t = q.type === 'abcd' && q.opts && q.opts[i] ? '<span><b>' + o[0] + '</b><small>' + esc(q.opts[i]) + '</small></span>' : '<b>' + o[0] + '</b>'; return '<button type=\"button\" class=\"opt' + (cur === o[1] ? ' on' : '') + '\" data-a=\"' + o[1] + '\" style=\"background:' + o[2] + '\"' + (dis ? ' disabled' : '') + '>' + t + '</button>'; }).join('');\n    } else {\n      opts.hidden = true; $('txt').hidden = false; $('ti').disabled = dis; $('ts').disabled = dis; $('ti').inputMode = q.type === 'num' ? 'decimal' : 'text'; if (cur && !$('ti').value) $('ti').value = cur;\n    }\n    if (locked) { $('sent').textContent = cur ? 'Answers are closed. You answered: ' + cur : 'Answers are closed.'; $('sent').className = ''; }\n    else if (!g) { $('sent').textContent = 'Waiting for your teacher to give you a group…'; $('sent').className = ''; }\n    else if (cur) { $('sent').textContent = '✓ Sent: ' + cur + (q.type === 'text' || q.type === 'num' ? '' : '  (tap another to change)'); $('sent').className = ''; }\n    tickTimer();\n  }\n  function timeUp() { var q = S && S.q; return !!(q && q.secs > 0 && left() <= 0); }\n  function left() { var q = S && S.q; if (!q || !(q.secs > 0)) return 1e9; return (q.left == null ? q.secs : q.left) - (Date.now() - recvAt) / 1000; }\n  var tmI = 0;\n  function tickTimer() {\n    clearInterval(tmI); var q = S && S.q, on = q && q.secs > 0 && S.mode === 'q'; $('tmw').hidden = $('tmt').hidden = !on; if (!on) return;\n    var f = function () { var l = Math.max(0, left()); $('tmb').style.width = Math.max(0, Math.min(100, l / q.secs * 100)) + '%'; $('tmb').style.background = l < 6 ? '#ef4444' : l < 15 ? '#f59e0b' : '#22c55e'; $('tmt').textContent = Math.ceil(l) + ' s'; if (l <= 0) { clearInterval(tmI); showQ(false, myGroup()); } };\n    f(); tmI = setInterval(f, 250);\n  }\n  function sendAnswer(a) {\n    var q = S && S.q; if (!q || !myGroup()) return; mine[q.id] = a; $('sent').textContent = 'Sending…'; $('sent').className = '';\n    [].forEach.call($('opts').children, function (b) { b.classList.toggle('on', b.getAttribute('data-a') === a); });\n    var n = ++retry, qid = q.id;\n    (function attempt(k) {\n      call('gSend', [pin, id, qid, a]).then(function (r) {\n        if (n !== retry) return;\n        if (r && r.ok) { $('sent').textContent = '✓ Sent: ' + a + (q.type === 'abcd' || q.type === 'tf' ? '  (tap another to change)' : ''); $('sent').className = ''; }\n        else if (r && r.kicked) { store('ipad_pin', null); pin = ''; showJoin(r.error); }\n        else if (r && r.rejoin) { join(true); setTimeout(function () { attempt(k + 1); }, 2500); }\n        else { $('sent').textContent = (r && r.error) || 'Not sent'; $('sent').className = 'bad'; }\n      }, function () { if (n !== retry) return; if (k < 6) { $('sent').textContent = 'Not sent yet: trying again…'; $('sent').className = 'bad'; setTimeout(function () { attempt(k + 1); }, 1500 * (k + 1)); } else { $('sent').textContent = 'Not sent. Check the Wi-Fi and tap again.'; $('sent').className = 'bad'; } });\n    })(0);\n  }\n  $('opts').addEventListener('click', function (e) { var b = e.target.closest('.opt'); if (b && !b.disabled) sendAnswer(b.getAttribute('data-a')); });\n  $('ts').addEventListener('click', function () { var v = $('ti').value.trim(); if (v) sendAnswer(v); });\n  $('ti').addEventListener('keydown', function (e) { if (e.key === 'Enter') { var v = $('ti').value.trim(); if (v) sendAnswer(v); } });\n\n  function showRes(g) {\n    show('res'); var r = S.res && g ? S.res[g.i] : null, h = '';\n    if (!g) h = '<div class=\"big\">Results</div>';\n    else if (!r) h = '<div class=\"big\">No answer from your group</div><div class=\"sm\">Next time, send an answer before the time runs out.</div>';\n    else if (r.ok) h = '<div class=\"big ok\">✔ Correct!</div><div class=\"mid\">+' + (r.pts || 0) + (r.pts === 1 ? ' point' : ' points') + '</div>';\n    else h = '<div class=\"big no\">✘ Not this time</div>';\n    if (S.ans) h += '<div class=\"sm\">Answer: <b>' + esc(S.ans) + '</b></div>';\n    if (S.board && S.board.length) h += '<div id=\"board\">' + S.board.map(function (b) { return '<div class=\"brow' + (g && g.i === b.i ? ' me' : '') + '\"><i style=\"background:' + esc(b.c) + '\"></i>' + esc(b.n) + '<b>' + b.pts + '</b></div>'; }).join('') + '</div>';\n    $('res').innerHTML = h;\n  }\n\n  // ---------------------------------------------------------------- the music pad\n  function showMusic() {\n    show('mus'); var cfg = S.music || {}, key = JSON.stringify([cfg.mode, cfg.scale, cfg.root, cfg.oct, cfg.inst]);\n    if (key === lastMusic) return; lastMusic = key;\n    var L = window.HudSynth ? window.HudSynth.padLayout(cfg) : [];\n    $('pads').innerHTML = L.map(function (d, i) { return '<div class=\"pad\" data-i=\"' + i + '\" style=\"--pc:hsl(' + d.hue + ',' + (d.k === 'd' ? 75 : 60) + '%,' + (d.k === 'd' ? 38 : 36) + '%)\">' + esc(d.label) + '</div>'; }).join('');\n    if (!audio()) { $('snd').hidden = false; }\n  }\n  $('snd').addEventListener('pointerdown', function () { audio(); $('snd').hidden = true; });\n  $('pads').addEventListener('pointerdown', function (e) {\n    var p = e.target.closest('.pad'); if (!p) return; e.preventDefault(); var i = +p.getAttribute('data-i');\n    p.classList.add('hit'); setTimeout(function () { p.classList.remove('hit'); }, 140);\n    if (audio() && kit && window.HudSynth) { var cfg = S && S.music || {}, L = window.HudSynth.padLayout(cfg); if (L[i]) window.HudSynth.hitPad(kit, L[i], cfg.inst || 'keys'); }\n    var now = Date.now(); if (S && S.music && S.music.relay && now - lastPress > 110) { lastPress = now; call('gMusic', [pin, id, i]).then(function () {}, function () {}); }\n  });\n\n  // ---------------------------------------------------------------- start / leave\n  document.addEventListener('pointerdown', function () { audio(); }, true);   // the first touch unlocks sound on iPadOS, so a tune from the teacher can play later\n  $('go').addEventListener('click', function () { join(false); });\n  $('pin').addEventListener('keydown', function (e) { if (e.key === 'Enter') join(false); });\n  $('out').addEventListener('click', function () { store('ipad_pin', null); pin = ''; S = null; me = null; showJoin(''); $('pin').value = ''; });\n  $('fs').addEventListener('click', function () { try { var d = document.documentElement; (d.requestFullscreen || d.webkitRequestFullscreen).call(d); } catch (e) {} });\n  id = store('ipad_id') || rid(); store('ipad_id', id); $('nm').value = store('ipad_nm') || ''; myName = $('nm').value;\n  var saved = PRE || store('ipad_pin') || ''; $('pin').value = saved;\n  window.__ipad = { join: join, state: function () { return { pin: pin, id: id, mode: S && S.mode, group: (myGroup() || {}).i || 0, ver: ver, started: started }; }, answer: sendAnswer };\n  if (saved) { pin = saved; if (store('ipad_pin') === saved) join(true); else showJoin(''); } else showJoin('');\n})();\n</script></body></html>\n";
function gpin_(c) { return String(c == null ? '' : c).replace(/[^0-9]/g, '').slice(0, 6); }
function gid_(d) { return String(d == null ? '' : d).replace(/[^A-Za-z0-9]/g, '').slice(0, 14); }
function gnone_() { return { ok: false, error: 'This PIN is not active. Ask your teacher to switch iPad groups on in the planner.' }; }
function gjson_(t, dflt) { try { return t ? JSON.parse(t) : dflt; } catch (x) { return dflt; } }
function gpub_(b) {
  var c = gpin_(b.c); if (!c) return { ok: false, error: 'No PIN' };
  var t = String(b.text == null ? '' : b.text); if (t.length > 60000) return { ok: false, error: 'Too much to send to the iPads' };
  var ch = CacheService.getScriptCache();
  ch.put('gS_' + c, t, G_TTL); ch.put('gV_' + c, String(Number(b.v) || Date.now()), G_TTL);
  if (!ch.get('gR_' + c)) ch.put('gR_' + c, '[]', G_TTL);
  return { ok: true };
}
function gput_(b) { return gpub_(b); }
function gev_(ch, c, key, cap, e) {                                  // the caller holds the script lock
  var q = gjson_(ch.get(key + c), { s: 0, ev: [] }); q.s++; e.s = q.s; e.t = Date.now(); q.ev.push(e);
  if (q.ev.length > cap) q.ev = q.ev.slice(-cap);
  ch.put(key + c, JSON.stringify(q), G_TTL); return q.s;
}
function gkick_(b) {
  var c = gpin_(b.c), id = gid_(b.d); if (!c) return { ok: false, error: 'No PIN' };
  var lock = LockService.getScriptLock(); try { lock.waitLock(8000); } catch (x) { return { ok: false, error: 'Busy: try again' }; }
  try {
    var ch = CacheService.getScriptCache(), R = gjson_(ch.get('gR_' + c), []);
    R = R.filter(function (r) { return r.id !== id; }); ch.put('gR_' + c, JSON.stringify(R), G_TTL); ch.remove('gP_' + c + '_' + id);
    var K = gjson_(ch.get('gK_' + c), []); if (K.indexOf(id) < 0) K.push(id); ch.put('gK_' + c, JSON.stringify(K.slice(-40)), G_TTL);      // a removed iPad is told so, instead of quietly joining again
    return { ok: true, n: R.length };
  } finally { lock.releaseLock(); }
}
function gclose_(b) {
  var c = gpin_(b.c); if (!c) return { ok: true };
  var ch = CacheService.getScriptCache(), R = gjson_(ch.get('gR_' + c), []), ks = ['gS_' + c, 'gV_' + c, 'gR_' + c, 'gQ_' + c, 'gM_' + c, 'gK_' + c];
  R.forEach(function (r) { ks.push('gP_' + c + '_' + r.id); });
  ch.removeAll(ks); return { ok: true };
}
// what the planner polls: who is connected, the answers and the music presses since last time
function gpoll_(c, after, mafter) {
  c = gpin_(c); var ch = CacheService.getScriptCache();
  var R = gjson_(ch.get('gR_' + c), null), act = !!ch.get('gS_' + c);
  if (!R) R = [];
  var keys = R.map(function (r) { return 'gP_' + c + '_' + r.id; }), P = keys.length ? ch.getAll(keys) : {}, now = Date.now();
  var devs = R.map(function (r) { var t = Number(P['gP_' + c + '_' + r.id]) || 0; return { id: r.id, n: r.n, i: r.i, on: t > 0 && now - t < 20000, seen: t }; });
  var Q = gjson_(ch.get('gQ_' + c), { s: 0, ev: [] }), M = gjson_(ch.get('gM_' + c), { s: 0, ev: [] }); after = Number(after); mafter = Number(mafter);
  var o = { ok: true, act: act, devs: devs, s: Q.s, m: M.s, ev: [], mev: [] };
  if (after >= 0) { if (after > Q.s) o.reset = true; else o.ev = Q.ev.filter(function (e) { return e.s > after; }); }
  if (mafter >= 0) { if (mafter > M.s) o.mreset = true; else o.mev = M.ev.filter(function (e) { return e.s > mafter; }); }
  return o;
}
// what the iPad page calls (google.script.run cannot reach functions whose names end in an underscore)
function gJoin(c, name, id, auto) {
  c = gpin_(c); var ch = CacheService.getScriptCache(), st = c ? ch.get('gS_' + c) : null; if (!st) return gnone_();
  var lock = LockService.getScriptLock(); try { lock.waitLock(8000); } catch (x) { return { ok: false, error: 'Busy: try again in a moment' }; }
  try {
    var R = gjson_(ch.get('gR_' + c), []), me = null, i; id = gid_(id);
    var K = gjson_(ch.get('gK_' + c), []), ki = id ? K.indexOf(id) : -1;
    if (ki >= 0) { if (auto) return { ok: false, kicked: true, error: 'Your teacher has removed this iPad. Type the PIN to join again.' }; K.splice(ki, 1); ch.put('gK_' + c, JSON.stringify(K), G_TTL); }      // the iPad's own Join button lets it back in
    name = String(name == null ? '' : name).replace(/[<>&"]/g, '').replace(/^\s+|\s+$/g, '').slice(0, 24);
    for (i = 0; i < R.length; i++) if (id && R[i].id === id) me = R[i];
    if (!me) {
      if (R.length >= G_MAX) return { ok: false, full: true, error: 'There are already ' + G_MAX + ' iPads connected.' };
      if (!id) id = 'd' + Math.floor(Math.random() * 1e9).toString(36);
      var used = {}; R.forEach(function (r) { used[r.i] = 1; }); var k = 1; while (used[k]) k++;
      me = { id: id, n: name || ('iPad ' + k), i: k }; R.push(me); ch.put('gR_' + c, JSON.stringify(R), G_TTL);
      gev_(ch, c, 'gQ_', G_EV, { k: 'j', d: me.id, n: me.n });
    } else if (name && name !== me.n) { me.n = name; ch.put('gR_' + c, JSON.stringify(R), G_TTL); gev_(ch, c, 'gQ_', G_EV, { k: 'j', d: me.id, n: me.n }); }
    ch.put('gP_' + c + '_' + me.id, String(Date.now()), 120);
    return { ok: true, id: me.id, n: me.n, i: me.i, v: ch.get('gV_' + c) || '0', text: st };
  } finally { lock.releaseLock(); }
}
function gKicked_(ch, c, id) { return gjson_(ch.get('gK_' + c), []).indexOf(id) >= 0; }
function gSync(c, id, v) {
  c = gpin_(c); id = gid_(id); var ch = CacheService.getScriptCache(), got = c ? ch.getAll(['gV_' + c, 'gR_' + c]) : {};
  var cur = got['gV_' + c]; if (!cur) return gnone_();
  var R = gjson_(got['gR_' + c], []), here = false, i; for (i = 0; i < R.length; i++) if (R[i].id === id) here = true;
  if (!here) return gKicked_(ch, c, id) ? { ok: false, kicked: true, error: 'Your teacher has removed this iPad. Type the PIN to join again.' } : { ok: false, rejoin: true, error: 'Joining again…' };
  ch.put('gP_' + c + '_' + id, String(Date.now()), 120);
  if (String(v) === String(cur)) return { ok: true, same: true, v: cur };
  var st = ch.get('gS_' + c); if (!st) return gnone_();
  return { ok: true, v: cur, text: st };
}
function gSend(c, id, q, a) {
  c = gpin_(c); id = gid_(id); var ch = CacheService.getScriptCache(); if (!c || !ch.get('gS_' + c)) return gnone_();
  var lock = LockService.getScriptLock(); try { lock.waitLock(8000); } catch (x) { return { ok: false, error: 'Busy: try again' }; }
  try {
    var R = gjson_(ch.get('gR_' + c), []), here = false, i; for (i = 0; i < R.length; i++) if (R[i].id === id) here = true;
    if (!here) return gKicked_(ch, c, id) ? { ok: false, kicked: true, error: 'Your teacher has removed this iPad. Type the PIN to join again.' } : { ok: false, rejoin: true, error: 'Joining again…' };
    var s = gev_(ch, c, 'gQ_', G_EV, { k: 'a', d: id, q: String(q == null ? '' : q).replace(/[^A-Za-z0-9_-]/g, '').slice(0, 16), a: String(a == null ? '' : a).slice(0, 140) });
    return { ok: true, s: s };
  } finally { lock.releaseLock(); }
}
function gMusic(c, id, i) {
  c = gpin_(c); id = gid_(id); var ch = CacheService.getScriptCache(); if (!c || !ch.get('gS_' + c)) return gnone_();
  var lock = LockService.getScriptLock(); try { lock.waitLock(5000); } catch (x) { return { ok: false, error: 'Busy' }; }
  try { return { ok: true, s: gev_(ch, c, 'gM_', G_MEV, { d: id, i: Math.max(0, Math.min(15, Number(i) || 0)) }) }; } finally { lock.releaseLock(); }
}
function ipadPage_(p) {
  var h = String(IPAD_HTML || '<p>The iPad page is missing from this script. Paste the whole script again.</p>').replace('__PIN__', gpin_(p.c));
  var o = HtmlService.createHtmlOutput(h).setTitle('Class iPad').setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
  try { o.addMetaTag('viewport', 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no'); } catch (e) {}
  try { o.addMetaTag('apple-mobile-web-app-capable', 'yes'); } catch (e) {}
  return o;
}

// ---------------------------------------------------------------------------------------------------------------------------
// Version 9: THE SCRIPT CAN UPDATE ITSELF. The HUD sends the newest script text; this script writes it into its own Apps Script
// project through the Apps Script API, saves a new version and moves the web-app deployment onto it, so the address (URL) and
// the key never change. It needs, once: the Apps Script API switched on (script.google.com/home/usersettings) and the three
// "script" permissions in this project's manifest (the HUD shows the manifest to paste), then run "authorise" again.
var UPD_SCOPES = ['https://www.googleapis.com/auth/script.scriptapp', 'https://www.googleapis.com/auth/script.projects', 'https://www.googleapis.com/auth/script.deployments', 'https://www.googleapis.com/auth/script.external_request'];
function scopesFor_(code) {   // the Google permissions a script text needs, worked out from the services it uses
  var map = [['SpreadsheetApp', 'https://www.googleapis.com/auth/spreadsheets'], ['CalendarApp', 'https://www.googleapis.com/auth/calendar'], ['DriveApp', 'https://www.googleapis.com/auth/drive'], ['FormApp', 'https://www.googleapis.com/auth/forms'], ['UrlFetchApp', 'https://www.googleapis.com/auth/script.external_request'], ['SlidesApp', 'https://www.googleapis.com/auth/presentations'], ['DocumentApp', 'https://www.googleapis.com/auth/documents'], ['LockService', 'https://www.googleapis.com/auth/script.locks'], ['MailApp', 'https://www.googleapis.com/auth/script.send_mail']], out = UPD_SCOPES.slice(), i;
  for (i = 0; i < map.length; i++) if (code.indexOf(map[i][0] + '.') >= 0 && out.indexOf(map[i][1]) < 0 && map[i][0] !== 'LockService') out.push(map[i][1]);
  return out;
}
function api_(method, path, body) {
  var o = { method: method, contentType: 'application/json', headers: { Authorization: 'Bearer ' + ScriptApp.getOAuthToken() }, muteHttpExceptions: true };
  if (body) o.payload = JSON.stringify(body);
  var r = UrlFetchApp.fetch('https://script.googleapis.com/v1/projects/' + ScriptApp.getScriptId() + path, o), c = r.getResponseCode(), t = r.getContentText(), j = {};
  try { j = JSON.parse(t); } catch (x) {}
  if (c >= 300) throw new Error('Google said no (' + c + '): ' + ((j.error && j.error.message) || String(t).slice(0, 200)));
  return j;
}
function updcheck_() {        // can this script reach its own project? (is the Apps Script API on, and are the permissions granted?)
  try { var j = api_('get', '/content'); return { ok: true, can: true, files: (j.files || []).length, v: VERSION }; }
  catch (e) { return { ok: true, can: false, v: VERSION, why: String(e && e.message ? e.message : e) }; }
}
function selfupdate_(b) {
  var code = String(b.code || ''), m = code.match(/var VERSION = (\d+);/);
  if (code.length < 20000 || code.indexOf('function doGet(') < 0 || code.indexOf('function doPost(') < 0 || !m) return { ok: false, error: 'That does not look like the HUD script, so nothing was changed' };
  var nv = +m[1]; if (nv < VERSION) return { ok: false, error: 'The script you sent (version ' + nv + ') is older than this one (' + VERSION + '), so nothing was changed' };
  if (nv === VERSION && !b.force) return { ok: true, same: true, v: VERSION };
  code = code.replace(/var KEY = '[^']*';/, function () { return "var KEY = '" + KEY.replace(/\\/g, '\\\\').replace(/'/g, "\\'") + "';"; }).replace(/var SHEET_ID = '[^']*';/, function () { return "var SHEET_ID = '" + String(SHEET_ID).replace(/\\/g, '\\\\').replace(/'/g, "\\'") + "';"; });   // this script keeps its own key and sheet
  var cur = api_('get', '/content'), files = cur.files || [], main = -1, man = -1, i;
  for (i = 0; i < files.length; i++) { if (files[i].type === 'SERVER_JS' && String(files[i].source || '').indexOf('function doGet(') >= 0) main = i; if (files[i].type === 'JSON' && files[i].name === 'appsscript') man = i; }
  if (main < 0) return { ok: false, error: 'I could not find the script file in this project' };
  files[main] = { name: files[main].name, type: 'SERVER_JS', source: code };
  var added = [];
  if (man >= 0) {             // keep the manifest, and add any Google permission the new script needs
    var mf = {}; try { mf = JSON.parse(files[man].source); } catch (x) {}
    if (mf.oauthScopes) { var need = scopesFor_(code); for (i = 0; i < need.length; i++) if (mf.oauthScopes.indexOf(need[i]) < 0) { mf.oauthScopes.push(need[i]); added.push(need[i]); } files[man] = { name: 'appsscript', type: 'JSON', source: JSON.stringify(mf, null, 2) }; }
  }
  var dep = null, deps = (api_('get', '/deployments').deployments || []), me = String(ScriptApp.getService().getUrl() || '');
  for (i = 0; i < deps.length; i++) if (deps[i].deploymentId && me.indexOf(deps[i].deploymentId) >= 0) dep = deps[i];
  if (!dep) return { ok: false, error: 'I could not tell which deployment this web app address belongs to, so nothing was changed. Update by hand this once (Deploy, Manage deployments).' };
  api_('put', '/content', { files: files });
  var ver = api_('post', '/versions', { description: 'Classroom HUD script ' + nv + ' (automatic update from version ' + VERSION + ')' });
  var cfg = dep.deploymentConfig || {};
  api_('put', '/deployments/' + dep.deploymentId, { deploymentConfig: { scriptId: ScriptApp.getScriptId(), versionNumber: ver.versionNumber, manifestFileName: cfg.manifestFileName || 'appsscript', description: 'HUD script ' + nv } });
  return { ok: true, from: VERSION, to: nv, version: ver.versionNumber, scopesAdded: added };
}

// ---- version 10: read a Google Slides file (needs the Google Slides permission). ?a=slideinfo&id=<presentation id>  (&notes=1 adds each slide's speaker notes)
function slideinfo_(p) {
  var pr = SlidesApp.openById(String(p.id || '')), sl = pr.getSlides(), out = [];
  for (var i = 0; i < sl.length && i < 200; i++) {
    var t = [], sh = sl[i].getShapes();
    for (var k = 0; k < sh.length; k++) { try { var s = sh[k].getText().asString().replace(/\s+$/, ''); if (s) t.push(s); } catch (x) {} }
    var o = { n: i + 1, id: sl[i].getObjectId(), text: t.join('\n').slice(0, 2000) };
    if (+p.notes) { try { o.notes = sl[i].getNotesPage().getSpeakerNotesShape().getText().asString().replace(/\s+$/, '').slice(0, 2000); } catch (x2) { o.notes = ''; } }
    out.push(o);
  }
  return { ok: true, title: pr.getName(), url: pr.getUrl(), slides: out.length, items: out };
}

// ---- version 11: the transcript (captions) of a YouTube video, for the HUD's YouTube player. ?a=yt&id=<video id>  (&ts=1 puts [m:ss] before each line, &lang=en)
function ytfetch_(url, opt) { opt = opt || {}; opt.muteHttpExceptions = true; var r = UrlFetchApp.fetch(url, opt); return { c: r.getResponseCode(), t: r.getContentText() }; }
function ytclean_(s) { return String(s || '').replace(/&amp;#39;|&#39;/g, "'").replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/ /g, ' ').replace(/[ \t\r\n]+/g, ' ').replace(/^\s+|\s+$/g, ''); }
function ytmmss_(sec) { sec = Math.max(0, Math.floor(sec)); var h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60; return (h ? h + ':' + (m < 10 ? '0' : '') + m : m) + ':' + (s < 10 ? '0' : '') + s; }
function ytTracks_(id) {
  var out = { tracks: [], title: '', how: '' }, r, j, i;
  var ctx = [{ client: { clientName: 'ANDROID', clientVersion: '20.10.38', androidSdkVersion: 30, hl: 'en', gl: 'GB' } }, { client: { clientName: 'WEB', clientVersion: '2.20250101.00.00', hl: 'en', gl: 'GB' } }];
  for (i = 0; i < ctx.length && !out.tracks.length; i++) {
    try {
      r = ytfetch_('https://www.youtube.com/youtubei/v1/player?prettyPrint=false', { method: 'post', contentType: 'application/json', payload: JSON.stringify({ context: ctx[i], videoId: id, contentCheckOk: true, racyCheckOk: true }), headers: { 'User-Agent': i === 0 ? 'com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip' : 'Mozilla/5.0', 'Accept-Language': 'en-GB,en;q=0.9' } });
      j = JSON.parse(r.t); out.how = ctx[i].client.clientName;
      if (j.videoDetails && j.videoDetails.title) out.title = j.videoDetails.title;
      var t = j.captions && j.captions.playerCaptionsTracklistRenderer && j.captions.playerCaptionsTracklistRenderer.captionTracks;
      if (t && t.length) out.tracks = t;
      else if (!out.err) out.err = (j.playabilityStatus && (j.playabilityStatus.reason || j.playabilityStatus.status)) || 'no captions listed';
    } catch (x) { out.err = String(x && x.message ? x.message : x); }
  }
  if (!out.tracks.length) {      // last try: the watch page itself
    try {
      r = ytfetch_('https://www.youtube.com/watch?v=' + id + '&hl=en', { headers: { 'Accept-Language': 'en-GB,en;q=0.9', 'User-Agent': 'Mozilla/5.0', Cookie: 'CONSENT=YES+1; SOCS=CAI' } });
      var m = /"captionTracks":(\[.*?\]),"audioTracks"/.exec(r.t) || /"captionTracks":(\[.*?\])/.exec(r.t);
      if (m) { out.tracks = JSON.parse(m[1]); out.how = 'page'; }
      var tm = /<title>(.*?) - YouTube<\/title>/.exec(r.t); if (tm && !out.title) out.title = ytclean_(tm[1]);
    } catch (x2) { if (!out.err) out.err = String(x2 && x2.message ? x2.message : x2); }
  }
  return out;
}
function yt_(p) {
  var id = String(p.id || '').replace(/[^\w-]/g, '').slice(0, 11);
  if (id.length !== 11) return { ok: false, error: 'That is not a YouTube video id' };
  var T = ytTracks_(id);
  if (!T.tracks.length) return { ok: true, found: false, title: T.title, why: T.err || 'This video has no captions' };
  var want = String(p.lang || 'en').toLowerCase(), tr = null, i;
  for (i = 0; i < T.tracks.length && !tr; i++) if (T.tracks[i].kind !== 'asr' && String(T.tracks[i].languageCode || '').toLowerCase().indexOf(want) === 0) tr = T.tracks[i];
  for (i = 0; i < T.tracks.length && !tr; i++) if (String(T.tracks[i].languageCode || '').toLowerCase().indexOf(want) === 0) tr = T.tracks[i];
  if (!tr) tr = T.tracks[0];
  var u = String(tr.baseUrl || '').replace(/&fmt=[^&]*/, ''), r = ytfetch_(u + '&fmt=json3', { headers: { 'Accept-Language': 'en-GB,en;q=0.9' } }), lines = [], ev, k, s, txt, j;
  if (r.c === 200 && r.t) {
    try { j = JSON.parse(r.t); } catch (x) { j = null; }
    if (j && j.events) for (i = 0; i < j.events.length; i++) {
      ev = j.events[i]; if (!ev.segs) continue;
      txt = ''; for (k = 0; k < ev.segs.length; k++) txt += ev.segs[k].utf8 || '';
      txt = ytclean_(txt); if (txt) lines.push({ t: Math.floor((ev.tStartMs || 0) / 1000), s: txt });
    }
  }
  if (!lines.length) {         // older XML form
    r = ytfetch_(u, { headers: { 'Accept-Language': 'en-GB,en;q=0.9' } });
    var re = /<text start="([\d.]+)"[^>]*>([\s\S]*?)<\/text>/g, mm;
    while ((mm = re.exec(r.t))) { txt = ytclean_(mm[2]); if (txt) lines.push({ t: Math.floor(+mm[1]), s: txt }); }
  }
  if (!lines.length) return { ok: true, found: false, title: T.title, why: 'The caption track came back empty (' + r.c + ')' };
  var ts = +p.ts, text = lines.map(function (l) { return (ts ? '[' + ytmmss_(l.t) + '] ' : '') + l.s; }).join(ts ? '\n' : ' ');
  return { ok: true, found: true, id: id, title: T.title, lang: tr.languageCode || '', auto: tr.kind === 'asr', via: T.how, n: lines.length, text: text, from: lines[0].t, to: lines[lines.length - 1].t };
}
// ---- version 12: the "Cube leaderboard" tab (the planner's Rubik's Cube window). ?a=lbget reads it, POST {a:'lbput', rows:[...]} replaces it.
var LB_TAB = 'Cube leaderboard', LB_HEAD = ['id', 'Name', 'Group', 'Time (s)', 'Penalty', 'Turns', 'Turns/s', 'When', 'Source', 'ms', 'Scramble', 'Moves'];
function lbtab_(make) { var b = book_(), s = b.getSheetByName(LB_TAB); if (!s && make) s = b.insertSheet(LB_TAB); return s; }
function lbget_() {
  var s = lbtab_(false); if (!s || s.getLastRow() < 2) return { ok: true, v: VERSION, rows: [] };
  var v = s.getRange(2, 1, s.getLastRow() - 1, LB_HEAD.length).getValues(), out = [], i, j, r;
  for (i = 0; i < v.length; i++) {
    if (!v[i][0]) continue; r = [];
    for (j = 0; j < v[i].length; j++) r.push(v[i][j] instanceof Date ? v[i][j].toISOString() : v[i][j]);
    out.push(r);
  }
  return { ok: true, v: VERSION, rows: out };
}
function lbput_(b) {
  var rows = (b.rows || []).slice(0, 5000), s = lbtab_(true), n = rows.length, i, j, r, clean = [], texts = [1, 2, 3, 5, 8, 9, 11, 12];
  for (i = 0; i < n; i++) {
    r = rows[i]; if (!r || !r[0]) continue; var o = [];
    for (j = 0; j < LB_HEAD.length; j++) o.push(r[j] == null ? '' : (typeof r[j] === 'number' ? r[j] : String(r[j]).slice(0, j >= 10 ? 4000 : 120)));
    clean.push(o);
  }
  s.clearContents(); s.getRange(1, 1, 1, LB_HEAD.length).setValues([LB_HEAD]).setFontWeight('bold'); s.setFrozenRows(1);
  if (clean.length) {
    for (j = 0; j < texts.length; j++) s.getRange(2, texts[j], clean.length, 1).setNumberFormat('@');
    s.getRange(2, 1, clean.length, LB_HEAD.length).setValues(clean);
  }
  return { ok: true, n: clean.length };
}

// ---- version 18: VIDEO DECKS. A Google Slides file with one black slide that the lesson's YouTube clip fills, so S19 plays it almost full screen.
// One deck is made for each video and remembered, so asking again for the same video gives the same deck back.
function hudVideoDeck_(vid, title) {
  var pres = SlidesApp.create(String(title).slice(0, 120)), W = pres.getPageWidth(), H = pres.getPageHeight(), sl = pres.getSlides()[0];
  sl.getPageElements().forEach(function (e) { e.remove(); });
  try { sl.getBackground().setSolidFill('#000000'); } catch (x) {}
  sl.insertVideo('https://www.youtube.com/watch?v=' + vid, 0, 0, W, H);
  pres.saveAndClose();
  return pres.getId();
}
function vdeck_(p) {
  var vid = String(p.v || '').replace(/[^A-Za-z0-9_-]/g, '');
  if (vid.length !== 11) return { ok: false, error: 'That is not a YouTube video id' };
  var props = PropertiesService.getScriptProperties(), key = 'vdeck_' + vid, id = props.getProperty(key), f;
  if (id) { try { f = DriveApp.getFileById(id); if (!f.isTrashed()) return { ok: true, id: id, url: f.getUrl(), title: f.getName(), made: false }; } catch (x) {} }
  var lock = LockService.getScriptLock();
  try { lock.waitLock(25000); } catch (x2) { return { ok: false, error: 'Google is busy: try again in a moment' }; }
  try {
    var title = String(p.t || ('Video - ' + vid)).slice(0, 120);
    id = hudVideoDeck_(vid, title);
    props.setProperty(key, id);
    return { ok: true, id: id, url: 'https://docs.google.com/presentation/d/' + id + '/edit', title: title, made: true };
  } catch (x3) { return { ok: false, error: String(x3 && x3.message ? x3.message : x3) }; }
  finally { lock.releaseLock(); }
}

// ---------- v19: HOMEWORK. The WordWall results of each homework, read from WordWall's own shareable results link (no password is used or kept).
// p.l is a list of  assignmentNumber.resultsLinkCode  joined by commas.  Each submission is read once and kept on the tab "HW WordWall".
function hwSheet_() {
  var b = book_(), sh = b.getSheetByName('HW WordWall');
  if (!sh) { sh = b.insertSheet('HW WordWall'); sh.getRange(1, 1, 1, 7).setValues([['Submission', 'Homework', 'Name typed', 'Correct', 'Out of', 'Handed in', 'Read']]); sh.setFrozenRows(1); }
  return sh;
}
function hwTag_(x, t) { var m = new RegExp('<' + t + '>([\\s\\S]*?)</' + t + '>').exec(x); return m ? m[1].replace(/&amp;/g, '&').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&apos;/g, "'").replace(/&quot;/g, '"') : ''; }
function hw_(p) {
  var ids = String(p.l || '').split(',').filter(function (x) { return /^\d{3,12}\.[0-9a-f]{32}$/.test(x); }).slice(0, 20);
  if (!ids.length) return { ok: false, error: 'No homework was asked for' };
  if (!p.daily) { try { hwRemember_(ids); } catch (xr) {} }                                              // v23: keep the list, for the daily check
  var lock = LockService.getScriptLock();
  try { lock.waitLock(25000); } catch (x0) { return { ok: false, error: 'Google is busy: try again in a moment' }; }
  try {
    var sh = hwSheet_(), last = sh.getLastRow(), rows = last > 1 ? sh.getRange(2, 1, last - 1, 8).getValues() : [], have = {}, by = {}, upd = {}, i;
    var bad = {};
    for (i = 0; i < rows.length; i++) { var r0 = rows[i], hid = String(r0[1]); if (String(r0[2]) === '?' && !(+r0[4])) { bad[String(r0[0])] = i + 2; continue; }      // v21: stored before WordWall's JSON was understood: read it again
      var e0 = [String(r0[2]), +r0[3] || 0, +r0[4] || 0, String(r0[5]), Math.max(0, +r0[7] || 0)];
      have[String(r0[0])] = 1; (by[hid] = by[hid] || []).push(e0);
      if (r0[7] === '' || r0[7] == null) upd[String(r0[0])] = { row: i + 2, e: e0 }; }                    // v22: no time stored yet: read it once more
    var res = UrlFetchApp.fetchAll(ids.map(function (x) { var a = x.split('.'); return { url: 'https://wordwall.net/resultajax/getgameresults?homeworkGameId=' + a[0] + '&resultGuid=' + a[1], muteHttpExceptions: true }; }));
    var out = {}, need = [], MAXN = 150;
    res.forEach(function (r, k) {
      var id = ids[k].split('.')[0], o = { q: 0, n: 0, s: by[id] || [] }; out[id] = o;
      if (r.getResponseCode() !== 200) { o.err = 'WordWall answered ' + r.getResponseCode(); return; }
      var j; try { j = JSON.parse(r.getContentText()); } catch (x1) { o.err = 'WordWall sent something that is not results'; return; }
      var gx = String(j.GameResultsXml || ''), m = /<numberofquestions>(\d+)</.exec(gx); o.q = m ? +m[1] : 0;
      if (!o.q && gx.charAt(0) === '{') { try { o.q = +JSON.parse(gx).numberOfQuestions || 0; } catch (xg) {} }       // v21: the JSON form
      var refs = j.References || []; o.n = refs.length;
      refs.forEach(function (rf) { if (!rf || rf.IsHidden || !/^\d+\/[0-9a-f]{32}$/.test(String(rf.Reference))) return; if (!have[rf.Reference] || upd[rf.Reference]) need.push({ id: id, ref: String(rf.Reference), at: String(rf.SubmissionTime || ''), q: o.q }); });
    });
    var more = need.length > MAXN; need = need.slice(0, MAXN);
    if (need.length) {
      var br = UrlFetchApp.fetchAll(need.map(function (n) { return { url: 'https://wordwalluser.blob.core.windows.net/assignment-playerstates/' + n.ref, muteHttpExceptions: true }; })), add = [];
      br.forEach(function (r, k) {
        var n = need[k]; if (r.getResponseCode() !== 200) return;
        var secs = -1, tm = 0, x = r.getContentText(), fn = hwTag_(x, 'forename'), sn = hwTag_(x, 'surname'), ans = x.split('<answer>').length - 1, ok = (x.match(/<correct>true<\/correct>/g) || []).length;
        if (x.replace(/^\s+/, '').charAt(0) === '{') {                                                    // v21: the JSON form
          try { var pj = JSON.parse(x), pl = pj.player || {}, aa = pj.answers || []; fn = String(pl.forename || ''); sn = String(pl.surname || ''); ans = aa.length; ok = aa.filter(function (z) { return z && z.correct === true; }).length; aa.forEach(function (z) { if (z && +z.timing > tm) tm = +z.timing; }); } catch (xp) {}
        }
        else { (x.match(/<timing>(\d+)<\/timing>/g) || []).forEach(function (z) { var v = +z.replace(/\D/g, ''); if (v > tm) tm = v; }); }
        if (tm > 0) secs = Math.round(tm / 1000);                                                          // v22: WordWall's timing is in milliseconds from the start; the last answer = how long it took
        var name = (fn + ' ' + sn).replace(/\s+/g, ' ').replace(/^[\s=+\-@]+/, '').trim().slice(0, 40) || '?', tot = Math.max(n.q, ans);
        if (upd[n.ref]) { try { sh.getRange(upd[n.ref].row, 8).setValue(secs); } catch (xu) {} upd[n.ref].e[4] = Math.max(0, secs); return; }
        if (bad[n.ref]) { try { sh.getRange(bad[n.ref], 1, 1, 8).setValues([[n.ref, n.id, name, ok, tot, n.at, new Date(), secs]]); } catch (xb) {} }
        else add.push([n.ref, n.id, name, ok, tot, n.at, new Date(), secs]);
        out[n.id].s.push([name, ok, tot, n.at, Math.max(0, secs)]);
      });
      if (add.length) sh.getRange(sh.getLastRow() + 1, 1, add.length, 8).setValues(add);
      try { if (String(sh.getRange(1, 8).getValue()) === '') sh.getRange(1, 8).setValue('Seconds'); } catch (xh) {}
    }
    return { ok: true, v: VERSION, at: Date.now(), more: more, r: out };
  } catch (x2) { return { ok: false, error: String(x2 && x2.message ? x2.message : x2) }; }
  finally { lock.releaseLock(); }
}

// ---------- v20: the QUESTIONS of a WordWall homework (for the paper version that is printed for students who have not done it online).
// p.l is the same list as for 'hw'.  For each homework: q = the questions, a = the answers, c = which answer is right for each question, type = WordWall's game type number.
function hwDict_(xml, tag) {
  var out = {}, re = new RegExp('<' + tag + '>([\\s\\S]*?)</' + tag + '>', 'g'), m, n = 0;
  while ((m = re.exec(xml)) && !n) {
    var er = /<entry>\s*<key>([\s\S]*?)<\/key>\s*<value>([\s\S]*?)<\/value>\s*<\/entry>/g, e;
    while ((e = er.exec(m[1]))) { out[hwTag_('<k>' + e[1] + '</k>', 'k')] = hwTag_('<v>' + e[2] + '</v>', 'v').replace(/&#(\d+);/g, function (z, d) { return String.fromCharCode(+d); }).slice(0, 400); n++; }
  }
  return out;
}
function hwq_(p) {
  var ids = String(p.l || '').split(',').filter(function (x) { return /^\d{3,12}\.[0-9a-f]{32}$/.test(x); }).slice(0, 20);
  if (!ids.length) return { ok: false, error: 'No homework was asked for' };
  try {
    var res = UrlFetchApp.fetchAll(ids.map(function (x) { var a = x.split('.'); return { url: 'https://wordwall.net/resultajax/getgameresults?homeworkGameId=' + a[0] + '&resultGuid=' + a[1], muteHttpExceptions: true }; })), out = {};
    res.forEach(function (r, k) {
      var id = ids[k].split('.')[0];
      if (r.getResponseCode() !== 200) { out[id] = { err: 'WordWall answered ' + r.getResponseCode() }; return; }
      var j; try { j = JSON.parse(r.getContentText()); } catch (x1) { out[id] = { err: 'WordWall sent something that is not results' }; return; }
      var xml = String(j.GameResultsXml || ''), t = /<gametype>(\d+)</.exec(xml);
      out[id] = { type: t ? +t[1] : 0, q: hwDict_(xml, 'questiondictionary'), a: hwDict_(xml, 'answerdictionary'), c: hwDict_(xml, 'correctdictionary') };
      if (xml.charAt(0) === '{') {                                                                         // v21: the JSON form
        try {
          var g = JSON.parse(xml), tx = function (z) { return String(z && z.text != null ? z.text : '').replace(/<[^>]*>/g, ' ').slice(0, 400); }, qq = {}, qa = {}, qc = {};
          (g.questions || []).forEach(function (z) { qq[String(z.key)] = tx(z); }); (g.answers || []).forEach(function (z) { qa[String(z.key)] = tx(z); });
          (g.correct || []).forEach(function (z) { var v = z && z.value; qc[String(z.key)] = String(Array.isArray(v) ? (v.length ? v[0] : '') : (v == null ? '' : v)); });
          out[id] = { type: +g.gameType || 0, q: qq, a: qa, c: qc };
        } catch (xj) {}
      }
    });
    return { ok: true, v: VERSION, r: out };
  } catch (x2) { return { ok: false, error: String(x2 && x2.message ? x2.message : x2) }; }
}

// ---------- v23: the DAILY check of WordWall homework (no HUD needed).
// Every homework the HUD has ever asked about is kept in the tab 'HW List'. hwDaily reads them all again; hwDailyOn makes Google run hwDaily once a day.
function hwRemember_(ids) {
  var b = book_(), sh = b.getSheetByName('HW List');
  if (!sh) { sh = b.insertSheet('HW List'); sh.getRange(1, 1, 1, 2).setValues([['Homework (id.key)', 'First seen']]); sh.setFrozenRows(1); }
  var last = sh.getLastRow(), have = {}, add = [];
  if (last > 1) sh.getRange(2, 1, last - 1, 1).getValues().forEach(function (r) { have[String(r[0])] = 1; });
  ids.forEach(function (x) { if (!have[x]) { have[x] = 1; add.push([x, new Date()]); } });
  if (add.length) sh.getRange(sh.getLastRow() + 1, 1, add.length, 2).setValues(add);
}
function hwDaily() {
  var sh = book_().getSheetByName('HW List'); if (!sh || sh.getLastRow() < 2) return 'No homework list yet: open H/W in the HUD once';
  var all = sh.getRange(2, 1, sh.getLastRow() - 1, 1).getValues().map(function (r) { return String(r[0]); }).filter(function (x) { return /^\d{3,12}\.[0-9a-f]{32}$/.test(x); }), n = 0, bad = 0;
  for (var i = 0; i < all.length; i += 10) {                                    // ten at a time keeps each run short
    var r = hw_({ l: all.slice(i, i + 10).join(','), daily: 1 });
    if (r && r.ok) n += Math.min(10, all.length - i); else bad++;
  }
  try { sh.getRange(1, 4, 1, 2).setValues([['Last daily check', new Date()]]); } catch (x) {}
  return 'Checked ' + n + ' of ' + all.length + ' homeworks' + (bad ? ', ' + bad + ' group(s) failed' : '');
}
function hwDailyOff() { ScriptApp.getProjectTriggers().forEach(function (t) { if (t.getHandlerFunction() === 'hwDaily') ScriptApp.deleteTrigger(t); }); return 'Daily check is off'; }
function hwDailyOn() { hwDailyOff(); ScriptApp.newTrigger('hwDaily').timeBased().everyDays(1).atHour(6).create(); return 'Daily check is on: every day at about 6 am'; }
