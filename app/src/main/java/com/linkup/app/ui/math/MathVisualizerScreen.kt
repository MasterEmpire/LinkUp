package com.linkup.app.ui.math

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView

private fun buildMathChalkboardHtml(): String = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; user-select: none; -webkit-user-select: none; }
html, body { margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden; background: #05060b; color: #f8fafc; font-family: 'Noto Sans Ethiopic', system-ui, sans-serif; }
.mv-wrap { display: flex; flex-direction: column; width: 100%; height: 100%; }
.mv-header {
  flex-shrink: 0; background: rgba(11,12,20,0.96); border-bottom: 1px solid rgba(255,255,255,0.1);
  padding: 10px 12px; display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.mv-h-left { display: flex; align-items: center; gap: 8px; min-width: 0; flex: 1; }
.mv-back {
  width: 34px; height: 34px; border-radius: 10px; background: rgba(255,255,255,0.07);
  border: 1px solid rgba(255,255,255,0.12); color: #e2e8f0; font-size: 16px; flex-shrink: 0;
}
.mv-title { font-size: 14px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.mv-crumbs { display: flex; align-items: center; gap: 4px; overflow-x: auto; }
.mv-crumb {
  background: transparent; border: none; color: #fcd34d; font-size: 12px; font-weight: 600;
  white-space: nowrap; padding: 2px 4px;
}
.mv-crumb.curr { color: #fff; font-weight: 700; }
.mv-map-btn, .mv-test-btn {
  padding: 6px 10px; border-radius: 9px; font-size: 12px; font-weight: 700; border: 1px solid rgba(129,140,248,0.4);
  background: rgba(99,102,241,0.2); color: #e0e7ff; flex-shrink: 0;
}
.mv-map-btn.ov { background: #f59e0b; color: #030712; border-color: #fbbf24; }
.mv-test-btn { border-color: rgba(251,191,36,0.35); background: rgba(245,158,11,0.14); color: #fde68a; }
.mv-temp-bar {
  flex-shrink: 0; background: #080910; border-bottom: 1px solid rgba(255,255,255,0.08);
  padding: 7px 10px; display: flex; align-items: center; gap: 6px; overflow-x: auto;
}
.mv-pill {
  flex-shrink: 0; padding: 5px 10px; border-radius: 99px; font-size: 11px;
  background: rgba(255,255,255,0.07); border: 1px solid rgba(255,255,255,0.12); color: #cbd5e1;
}
.mv-pill.act { background: #e11d48; border-color: #fb7185; color: #fff; font-weight: 700; }
.mv-paste-pill {
  flex-shrink: 0; margin-left: auto; padding: 5px 10px; border-radius: 9px; font-size: 11px; font-weight: 700;
  background: rgba(245,158,11,0.18); border: 1px solid rgba(251,191,36,0.45); color: #fde68a;
}
.mv-stage {
  flex: 1; position: relative; overflow: hidden; touch-action: none;
  background-color: #05060b;
  background-image: radial-gradient(rgba(255,255,255,0.06) 1px, transparent 1px);
  background-size: 24px 24px;
}
.mv-transform { position: absolute; top: 0; left: 0; transform-origin: top left; will-change: transform; }
.mv-inner { position: relative; padding: 36px; display: inline-block; }
.mv-svg { position: absolute; inset: 0; width: 100%; height: 100%; pointer-events: none; z-index: 20; }
.mv-subtree { display: flex; align-items: flex-start; gap: 56px; position: relative; z-index: 10; }
.mv-right-stack { display: flex; flex-direction: column; gap: 24px; padding-top: 6px; }
.mv-col {
  width: min(86vw, 410px); flex-shrink: 0; border-radius: 20px; padding: 12px;
  border: 1.5px solid rgba(255,255,255,0.12); background: rgba(10,12,21,0.92);
}
.mv-col.act { border-color: rgba(251,113,133,0.6); box-shadow: 0 12px 34px rgba(251,113,133,0.15); }
.mv-col-hdr { padding-bottom: 8px; margin-bottom: 8px; border-bottom: 1px solid rgba(255,255,255,0.1); font-size: 12px; font-weight: 700; color: #e2e8f0; }
.mv-beats { display: flex; flex-direction: column; gap: 8px; }
.mv-hero {
  border-radius: 16px; background: #121426; border: 1.5px solid rgba(251,191,36,0.4);
  padding: 13px 14px;
}
.mv-hero.foc { border: 2px solid rgba(251,113,133,0.8); }
.mv-hero.sol { background: linear-gradient(to bottom, #121926, #0f141e); border-color: rgba(52,211,153,0.65); }
.mv-hero.cp { background: rgba(16,185,129,0.12); border: 2px solid rgba(52,211,153,0.55); }
.mv-before { padding-bottom: 8px; overflow-x: auto; }
.mv-after { padding-top: 8px; overflow-x: auto; }
.mv-after.has-b { border-top: 1px solid rgba(255,255,255,0.1); }
.mv-mid { display: flex; gap: 10px; padding: 4px 0 4px 6px; }
.mv-rail { width: 2px; background: linear-gradient(to bottom, rgba(251,113,133,0.8), rgba(255,255,255,0.3)); flex-shrink: 0; }
.mv-lbl { font-size: 12px; font-weight: 600; color: #f1f5f9; line-height: 1.38; }
.mv-deeper {
  margin-top: 7px; padding: 5px 11px; border-radius: 99px; border: none;
  background: linear-gradient(to right, #f97316, #f59e0b); color: #030712; font-size: 11px; font-weight: 700;
}
.mv-deeper.done { background: rgba(16,185,129,0.2); border: 1px solid rgba(52,211,153,0.5); color: #a7f3d0; }
.mv-row {
  width: 100%; text-align: left; border-radius: 14px; background: rgba(12,14,23,0.82);
  border: 1px solid rgba(255,255,255,0.1); padding: 9px 12px; display: flex; align-items: center; justify-content: space-between; gap: 8px; color: #94a3b8;
}
.mv-row.sol { background: rgba(16,185,129,0.08); border-color: rgba(52,211,153,0.3); }
.mv-math { display: inline-flex; flex-wrap: wrap; align-items: center; gap: 0.2em; font-size: 19px; font-weight: 600; color: #f1f5f9; }
.mv-math-sm { display: inline-flex; flex-wrap: wrap; align-items: center; gap: 0.16em; font-size: 14px; color: #9ca3af; }
.mv-var { font-family: Georgia, serif; font-style: italic; font-weight: 700; }
.mv-op { color: #94a3b8; }
.mv-sup { font-size: 0.58em; font-weight: 700; vertical-align: super; }
.is-acc { color: #fb7185 !important; }
.mv-frac { display: inline-flex; flex-direction: column; align-items: center; vertical-align: middle; margin: 0 3px; }
.mv-fbar { width: 100%; height: 2px; background: #cbd5e1; margin: 2px 0; }
.mv-box { display: inline-flex; align-items: center; padding: 3px 9px; border-radius: 9px; border: 2px solid #34d399; background: rgba(16,185,129,0.16); color: #fff; }
.mv-cut { text-decoration: line-through; text-decoration-color: #fb7185; text-decoration-thickness: 2.5px; opacity: 0.55; }
.mv-rep { font-size: 11px; color: #34d399; font-weight: 700; margin-left: 2px; vertical-align: super; }
.mv-dots { margin-top: 8px; padding-top: 8px; border-top: 1px solid rgba(255,255,255,0.1); display: flex; justify-content: space-between; align-items: center; }
.mv-pip { width: 8px; height: 8px; border-radius: 99px; border: none; background: rgba(148,163,184,0.5); margin: 0 3px; }
.mv-pip.act { width: 20px; background: #f43f5e; }
.mv-hud { position: absolute; bottom: 10px; right: 10px; z-index: 30; display: flex; gap: 4px; background: rgba(11,12,20,0.9); border: 1px solid rgba(255,255,255,0.15); border-radius: 99px; padding: 3px 6px; }
.mv-hud button { background: transparent; border: none; color: #e2e8f0; font-size: 12px; font-weight: 700; padding: 4px 7px; border-radius: 99px; }
.mv-footer { flex-shrink: 0; background: rgba(10,11,18,0.96); border-top: 1px solid rgba(255,255,255,0.1); padding: 8px 12px; display: flex; gap: 8px; }
.mv-prev { width: 46px; height: 42px; border-radius: 12px; background: rgba(255,255,255,0.07); border: 1px solid rgba(255,255,255,0.15); color: #fff; font-size: 16px; }
.mv-next { flex: 1; height: 42px; border-radius: 12px; border: none; background: linear-gradient(to right, #e11d48, #db2777); color: #fff; font-size: 14px; font-weight: 700; }
.mv-prev:disabled, .mv-next:disabled { opacity: 0.35; }
.mv-cp-in { width: 100%; background: #0b0d14; border: 1px solid rgba(52,211,153,0.4); border-radius: 10px; padding: 8px; color: #fff; margin-top: 8px; user-select: text; -webkit-user-select: text; }
.mv-modal { position: fixed; inset: 0; background: rgba(0,0,0,0.8); z-index: 50; display: none; align-items: center; justify-content: center; padding: 16px; }
.mv-modal-box { width: 100%; max-width: 440px; background: #0d0f18; border: 1px solid rgba(255,255,255,0.15); border-radius: 18px; padding: 16px; }
.mv-modal-box textarea { width: 100%; min-height: 150px; background: #06070c; border: 1px solid rgba(255,255,255,0.16); border-radius: 10px; color: #fff; padding: 8px; font-family: monospace; font-size: 12px; user-select: text; -webkit-user-select: text; }
</style>
</head>
<body>
<div class="mv-wrap">
  <div class="mv-header">
    <div class="mv-h-left">
      <button class="mv-back" onclick="MathBridge.onClose()">‹</button>
      <div id="hdr-title" class="mv-title">Math Canvas</div>
      <div id="hdr-crumbs" class="mv-crumbs" style="display:none;"></div>
    </div>
    <button id="map-btn" class="mv-map-btn" style="display:none;" onclick="toggleMap()">🗺️ Map</button>
    <button class="mv-test-btn" onclick="toggleTemp()">🧪</button>
  </div>
  <div id="temp-bar" class="mv-temp-bar"></div>
  <div id="stage" class="mv-stage">
    <div id="cam" class="mv-transform">
      <div id="inner" class="mv-inner">
        <svg id="svg" class="mv-svg"></svg>
        <div id="root"></div>
      </div>
    </div>
    <div class="mv-hud">
      <button onclick="zoomBy(0.8)">−</button>
      <button onclick="zoomBy(1.25)">+</button>
      <button style="background:#e11d48;" onclick="recenter()">🎯</button>
      <button onclick="resetAll()">↺</button>
    </div>
  </div>
  <div class="mv-footer">
    <button id="btn-back-parent" class="mv-prev" style="width:auto;padding:0 12px;display:none;color:#fde68a;" onclick="goParent()">↩ Back</button>
    <button id="btn-prev" class="mv-prev" onclick="prevStep()">←</button>
    <button id="btn-next" class="mv-next" onclick="nextStep()">Next →</button>
  </div>
</div>
<div id="paste-modal" class="mv-modal" onclick="closePaste()">
  <div class="mv-modal-box" onclick="event.stopPropagation()">
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
      <b>Paste Lesson JSON</b>
      <button class="mv-back" onclick="closePaste()">✕</button>
    </div>
    <textarea id="paste-ta" placeholder='{"title":"...","beats":[...]}'></textarea>
    <div id="paste-err" style="color:#fda4af;font-size:12px;margin:6px 0;"></div>
    <button class="mv-next" style="width:100%;margin-top:8px;" onclick="loadPasted()">✓ Load & Play</button>
  </div>
</div>
<script>
var PRESETS = [
  {
    key: 'nested_expr',
    label: '3(2x - 5)² - 7(x + 4)',
    data: {
      title: '3(2x - 5)² - 7(x + 4) ን ማቃለል',
      beats: [
        { label: 'መነሻ ጥያቄ', tokens: [{ id:'c3', text:'3' }, { type:'paren', id:'p_sq', exp:'2', inner:[{ id:'p_in1', text:'2x - 5' }] }, { id:'c7', text:'- 7' }, { type:'paren', id:'p_lin', inner:[{ id:'p_in2', text:'x + 4' }] }] },
        {
          summaryLabel: 'ዘርጋ • ቅንፉን አስወግድ',
          frames: [
            {
              label: '(a - b)² = a² - 2ab + b² በመጠቀም ዘርጋ',
              detail: {
                title: '(2x - 5)²',
                beats: [
                  { label: 'መነሻ ክፍል', tokens: [{ type:'paren', id:'d_psq', exp:'2', inner:[{ id:'d_in', text:'2x - 5' }] }] },
                  { label: '(2x)² - 2(2x)(5) + 5²', tokens: [{ type:'paren', id:'d_2x', exp:'2', accent:true, inner:[{ id:'d_2x_i', text:'2x' }] }, { id:'d_mid', text:'- 2 × 2x × 5', accent:true }, { id:'d_5sq', text:'+ 5', exp:'2', accent:true }] },
                  { label: '4x² - 20x + 25', isSolution:true, tokens: [{ id:'d_4x2', text:'4x', exp:'2', accent:true }, { id:'d_20x', text:'- 20x', accent:true }, { id:'d_25', text:'+ 25', accent:true }] }
                ]
              },
              tokens: [{ id:'c3', text:'3' }, { type:'paren', id:'p_exp', accent:true, inner:[{ id:'e_1', text:'4x', exp:'2' }, { id:'e_2', text:'- 20x + 25' }] }, { id:'c7', text:'- 7' }, { type:'paren', id:'p_lin', inner:[{ id:'p_in2', text:'x + 4' }] }]
            },
            {
              label: '-7 ን በቅንፉ ውስጥ አሰራጭ (-7(x + 4))',
              tokens: [{ id:'c3', text:'3' }, { type:'paren', id:'p_exp', inner:[{ id:'e_1', text:'4x', exp:'2' }, { id:'e_2', text:'- 20x + 25' }] }, { id:'t7x', text:'- 7x', accent:true }, { id:'t28', text:'- 28', accent:true }]
            }
          ]
        },
        { label: '3 ን በቅንፉ ውስጥ አሰራጭ', tokens: [{ id:'t12x2', text:'12x', exp:'2', accent:true }, { id:'t60x', text:'- 60x', accent:true }, { id:'t75', text:'+ 75', accent:true }, { id:'t7x', text:'- 7x' }, { id:'t28', text:'- 28' }] },
        { label: 'ተመሳሳይ ቃላትን ሰብስብ (-60x - 7x)', tokens: [{ id:'t12x2', text:'12x', exp:'2' }, { id:'t67x', text:'- 67x', accent:true }, { id:'t75', text:'+ 75' }, { id:'t28', text:'- 28' }] },
        { label: 'ቁጥሮቹን አቀናንስ → መልስ', isSolution:true, tokens: [{ type:'box', id:'pmBox', inner:[{ id:'t12x2', text:'12x', exp:'2' }, { id:'t67x', text:'- 67x' }, { id:'t47', text:'+ 47', accent:true }] }] }
      ]
    }
  },
  {
    key: 'linear_eq',
    label: '2x + 5 = 15',
    data: {
      title: '2x + 5 = 15 ን መፍታት',
      beats: [
        { label: 'መነሻ ጥያቄ', tokens: [{ id:'t2x', text:'2x' }, { id:'t5', text:'+ 5' }, { id:'teq', text:'=' }, { id:'t15', text:'15' }] },
        { label: '+5 ን ወደ ቀኝ አሸጋግር', tokens: [{ id:'t2x', text:'2x' }, { id:'teq', text:'=' }, { id:'t15', text:'15' }, { id:'t5', text:'- 5', accent:true }] },
        { label: '15 - 5 = 10', tokens: [{ id:'t2x', text:'2x' }, { id:'teq', text:'=' }, { id:'t10', text:'10', accent:true }] },
        { type:'checkpoint', question:'2x = 10 ከሆነ፣ የ x ዋጋ ስንት ነው?', expected:['5','x=5'], hint:'10 ን ለ 2 አካፍለው!' },
        { label: 'ሁለቱንም ጎን ለ 2 አካፍል', tokens: [{ type:'frac', id:'fL', num:[{ id:'t2', text:'2', cut:true }, { id:'tx', text:'x' }], den:[{ id:'t2d', text:'2', cut:true, accent:true }] }, { id:'teq', text:'=' }, { type:'frac', id:'fR', num:[{ id:'t10', text:'10' }], den:[{ id:'t2r', text:'2', accent:true }] }] },
        { label: 'መልስ (Solution)', isSolution:true, tokens: [{ type:'box', id:'ansBox', inner:[{ id:'tx', text:'x' }, { id:'teq', text:'=' }, { id:'tans', text:'5', accent:true }] }] }
      ]
    }
  },
  {
    key: 'fraction',
    label: '6x / 4',
    data: {
      title: 'ክፍልፋይ ማቃለል (6x / 4)',
      beats: [
        { label: 'መነሻ ክፍልፋይ', tokens: [{ type:'frac', id:'fr1', num:[{ id:'f6', text:'6' }, { id:'fx', text:'x' }], den:[{ id:'f4', text:'4' }] }] },
        { label: '6 እና 4 ን በ 2 ሰርዝ', tokens: [{ type:'frac', id:'fr2', num:[{ id:'f6', text:'6', cut:true, replaceWith:'3' }, { id:'fx', text:'x' }], den:[{ id:'f4', text:'4', cut:true, replaceWith:'2' }] }] },
        { label: 'መልስ (Solution)', isSolution:true, tokens: [{ type:'box', id:'frBox', inner:[{ type:'frac', id:'fr3', num:[{ id:'f3', text:'3', accent:true }, { id:'fx', text:'x' }], den:[{ id:'f2', text:'2', accent:true }] }] }] }
      ]
    }
  }
];

var lesson = null, registry = new Map(), rootNode = null, navPath = [], nodeSeq = 0;
var cam = { x: 20, y: 20, scale: 0.9 }, isOverview = false, tempOpen = true, activeKey = 'nested_expr';

function esc(s) { return String(s || '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;'); }
function framesOf(b) { return (!b || b.type === 'checkpoint') ? [] : (Array.isArray(b.frames) && b.frames.length ? b.frames : [b]); }
function finalTokensOf(b) { var fs = framesOf(b); return fs.length ? (fs[fs.length - 1].tokens || []) : []; }
function fmtMath(txt) {
  var out = '';
  for (var i = 0; i < txt.length; i++) {
    var c = txt[i];
    if (/[a-zA-Z]/.test(c)) out += '<span class="mv-var">' + c + '</span>';
    else if ('+-=×÷→'.indexOf(c) !== -1) out += '<span class="mv-op">' + c + '</span>';
    else out += esc(c);
  }
  return out;
}
function renderTok(tok) {
  if (!tok) return '';
  if (tok.type === 'tight') return (tok.items || []).map(renderTok).join('');
  if (tok.type === 'paren') {
    var sup = tok.exp ? '<span class="mv-sup">' + esc(tok.exp) + '</span>' : '';
    return '<span class="' + (tok.accent ? 'is-acc' : '') + '">(' + (tok.inner || []).map(renderTok).join('') + ')' + sup + '</span>';
  }
  if (tok.type === 'frac') {
    return '<span class="mv-frac"><span>' + (tok.num || []).map(renderTok).join('') + '</span><span class="mv-fbar"></span><span>' + (tok.den || []).map(renderTok).join('') + '</span></span>';
  }
  if (tok.type === 'box') return '<span class="mv-box">' + (tok.inner || []).map(renderTok).join('') + '</span>';
  var sup2 = tok.exp ? '<span class="mv-sup">' + esc(tok.exp) + '</span>' : '';
  var inner = fmtMath(tok.text || '') + sup2;
  if (tok.cut) inner = '<span class="mv-cut">' + inner + '</span>' + (tok.replaceWith ? '<span class="mv-rep">' + esc(tok.replaceWith) + '</span>' : '');
  return '<span class="' + (tok.accent ? 'is-acc' : '') + '">' + inner + '</span>';
}
function makeCol(title, beats, parentId, bIdx, fIdx) {
  var id = 'c_' + (++nodeSeq);
  var initIdx = beats.length > 1 ? 1 : 0;
  var node = { id:id, title:title, beats:beats, activeIdx:initIdx, frameIdx:0, isRevealed:(initIdx===0), parentId:parentId, anchorBeatIdx:bIdx, anchorFrameIdx:fIdx, done:false, children:new Map() };
  registry.set(id, node);
  return node;
}
function curCol() { return registry.get(navPath[navPath.length - 1]); }
function beforeTokens(col, bIdx, fIdx) {
  var fs = framesOf(col.beats[bIdx]);
  if (fIdx > 0 && fs[fIdx - 1]) return fs[fIdx - 1].tokens;
  for (var i = bIdx - 1; i >= 0; i--) {
    if (col.beats[i] && col.beats[i].type !== 'checkpoint') return finalTokensOf(col.beats[i]);
  }
  return null;
}
function loadLesson(obj) {
  lesson = obj; registry.clear(); nodeSeq = 0; isOverview = false;
  rootNode = makeCol(obj.title || 'Main', obj.beats || [], null, 0, 0);
  navPath = [rootNode.id];
  render();
}
function renderPresetBar() {
  var bar = document.getElementById('temp-bar');
  bar.style.display = tempOpen ? 'flex' : 'none';
  bar.innerHTML = '';
  PRESETS.forEach(function(p) {
    var b = document.createElement('button');
    b.className = 'mv-pill' + (activeKey === p.key ? ' act' : '');
    b.textContent = p.label;
    b.onclick = function() { activeKey = p.key; loadLesson(p.data); };
    bar.appendChild(b);
  });
  var pb = document.createElement('button');
  pb.className = 'mv-paste-pill';
  pb.textContent = '📥 Paste JSON';
  pb.onclick = function() { document.getElementById('paste-modal').style.display = 'flex'; };
  bar.appendChild(pb);
}
function buildSubtree(col, specs) {
  var wrap = document.createElement('div');
  wrap.className = 'mv-subtree';
  var focused = curCol();
  var isFoc = col.id === focused.id;
  var box = document.createElement('div');
  box.className = 'mv-col' + (isFoc ? ' act' : '');
  box.setAttribute('data-cid', col.id);
  if (col.parentId || navPath.length > 1) {
    var h = document.createElement('div'); h.className = 'mv-col-hdr'; h.textContent = col.parentId ? col.title : 'Main';
    box.appendChild(h);
  }
  var list = document.createElement('div'); list.className = 'mv-beats';
  col.beats.forEach(function(beat, idx) {
    if (idx === col.activeIdx) {
      if (beat.type === 'checkpoint') {
        var cp = document.createElement('div'); cp.className = 'mv-hero cp';
        cp.innerHTML = '<div style="font-size:11px;color:#6ee7b7;font-weight:700;">CHECK-IN</div><div style="margin-top:4px;font-weight:600;color:#d1fae5;">' + esc(beat.question) + '</div><input class="mv-cp-in" placeholder="መልሱን ጻፍ..." /><div style="margin-top:8px;display:flex;gap:8px;"><button class="mv-deeper" style="background:#10b981;margin:0;" id="cp-go">አረጋግጥ</button><button class="mv-deeper" style="background:rgba(255,255,255,0.12);color:#fff;margin:0;" id="cp-skip">Skip →</button></div><div id="cp-fb" style="font-size:12px;margin-top:6px;"></div>';
        cp.querySelector('#cp-go').onclick = function() {
          var v = cp.querySelector('.mv-cp-in').value.trim().toLowerCase().replace(/\s+/g,'');
          var ok = (beat.expected || []).some(function(a) { return a.toLowerCase().replace(/\s+/g,'') === v; });
          var fb = cp.querySelector('#cp-fb');
          if (ok) { fb.style.color = '#6ee7b7'; fb.textContent = 'ትክክል ነው!'; setTimeout(nextStep, 500); }
          else { fb.style.color = '#fcd34d'; fb.textContent = 'ፍንጭ: ' + (beat.hint || ''); }
        };
        cp.querySelector('#cp-skip').onclick = function() { nextStep(); };
        list.appendChild(cp); return;
      }
      var fs = framesOf(beat);
      var fIdx = Math.min(col.frameIdx, Math.max(0, fs.length - 1));
      var fr = fs[fIdx];
      var bToks = beforeTokens(col, idx, fIdx);
      var showAfter = !isFoc || !bToks || col.isRevealed;
      var hero = document.createElement('div');
      hero.className = 'mv-hero' + (beat.isSolution ? ' sol' : '') + (isFoc ? ' foc' : '');
      hero.setAttribute('data-anchor', col.id + ':' + idx + ':' + fIdx);
      if (bToks) {
        var bDiv = document.createElement('div'); bDiv.className = 'mv-before';
        bDiv.innerHTML = '<div class="mv-math">' + bToks.map(renderTok).join('') + '</div>';
        hero.appendChild(bDiv);
        var mid = document.createElement('div'); mid.className = 'mv-mid';
        var ch = col.children.get(idx + ':' + fIdx);
        mid.innerHTML = '<div class="mv-rail"></div><div><div class="mv-lbl">' + esc(fr.label) + '</div>' + (fr.detail && showAfter ? '<button class="mv-deeper' + (ch && ch.done ? ' done' : '') + '">Explain how →</button>' : '') + '</div>';
        if (fr.detail && showAfter) {
          mid.querySelector('.mv-deeper').onclick = function(e) { e.stopPropagation(); openBranch(col, idx, fIdx, fr); };
        }
        hero.appendChild(mid);
      } else {
        var tm = document.createElement('div'); tm.style.cssText = 'font-size:11px;color:#fda4af;margin-bottom:4px;'; tm.textContent = fr.label || 'መነሻ';
        hero.appendChild(tm);
      }
      if (showAfter) {
        var aDiv = document.createElement('div'); aDiv.className = 'mv-after' + (bToks ? ' has-b' : '');
        aDiv.innerHTML = '<div class="mv-math">' + (fr.tokens || []).map(renderTok).join('') + '</div>';
        hero.appendChild(aDiv);
      }
      if (fs.length > 1) {
        var dots = document.createElement('div'); dots.className = 'mv-dots';
        fs.forEach(function(_, fi) {
          var p = document.createElement('button'); p.className = 'mv-pip' + (fi === fIdx ? ' act' : '');
          p.onclick = function(e) { e.stopPropagation(); col.frameIdx = fi; col.isRevealed = true; render(); };
          dots.appendChild(p);
        });
        hero.appendChild(dots);
      }
      list.appendChild(hero);
    } else {
      if (idx === 0 && col.activeIdx === 1 && col.frameIdx === 0 && !col.isRevealed) return;
      var row = document.createElement('button');
      row.className = 'mv-row' + (beat.isSolution ? ' sol' : '');
      row.innerHTML = '<div style="min-width:0;flex:1;"><div class="mv-math-sm">' + (beat.type === 'checkpoint' ? esc(beat.question) : finalTokensOf(beat).map(renderTok).join('')) + '</div><div style="font-size:11px;margin-top:3px;">' + esc(beat.summaryLabel || beat.label || '') + '</div></div><span>⌄</span>';
      row.onclick = function() {
        navPath = pathTo(col.id);
        col.activeIdx = idx; col.frameIdx = 0; col.isRevealed = true;
        render();
      };
      list.appendChild(row);
    }
  });
  box.appendChild(list);
  wrap.appendChild(box);

  var activeSet = new Set(navPath);
  var kids = [];
  col.children.forEach(function(child, key) {
    if (activeSet.has(child.id) || isOverview) {
      kids.push(child);
      specs.push({ pId: col.id, cId: child.id, anchor: col.id + ':' + key, done: child.done });
    }
  });
  if (kids.length) {
    var rs = document.createElement('div'); rs.className = 'mv-right-stack';
    kids.forEach(function(k) { rs.appendChild(buildSubtree(k, specs)); });
    wrap.appendChild(rs);
  }
  return wrap;
}
function pathTo(cid) {
  var p = []; var c = registry.get(cid);
  while (c) { p.unshift(c.id); c = c.parentId ? registry.get(c.parentId) : null; }
  return p;
}
function drawCurves(specs) {
  var svg = document.getElementById('svg');
  var inner = document.getElementById('inner');
  var ir = inner.getBoundingClientRect();
  svg.innerHTML = '';
  svg.setAttribute('viewBox', '0 0 ' + ir.width + ' ' + ir.height);
  specs.forEach(function(s) {
    var pEl = document.querySelector('[data-cid="' + s.pId + '"]');
    var cEl = document.querySelector('[data-cid="' + s.cId + '"]');
    if (!pEl || !cEl) return;
    var pr = pEl.getBoundingClientRect();
    var cr = cEl.getBoundingClientRect();
    var x1 = pr.right - ir.left, y1 = pr.top + 80 - ir.top;
    var x2 = cr.left - ir.left, y2 = cr.top + 48 - ir.top;
    var mx = (x1 + x2) / 2;
    var path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
    path.setAttribute('d', 'M ' + x1 + ' ' + y1 + ' C ' + mx + ' ' + y1 + ', ' + mx + ' ' + y2 + ', ' + x2 + ' ' + y2);
    path.setAttribute('fill', 'none'); path.setAttribute('stroke', '#f59e0b'); path.setAttribute('stroke-width', '2.4');
    svg.appendChild(path);
    if (s.done) {
      var rp = document.createElementNS('http://www.w3.org/2000/svg', 'path');
      rp.setAttribute('d', 'M ' + x2 + ' ' + (y2 + 30) + ' C ' + mx + ' ' + (y2 + 30) + ', ' + mx + ' ' + (y1 + 30) + ', ' + x1 + ' ' + (y1 + 30));
      rp.setAttribute('fill', 'none'); rp.setAttribute('stroke', '#34d399'); rp.setAttribute('stroke-width', '2.4');
      svg.appendChild(rp);
    }
  });
}
function applyCam() {
  document.getElementById('cam').style.transform = 'translate3d(' + cam.x + 'px,' + cam.y + 'px,0) scale(' + cam.scale + ')';
}
function recenter() {
  var st = document.getElementById('stage');
  var ir = document.getElementById('inner').getBoundingClientRect();
  var target = isOverview ? document.getElementById('inner') : (document.querySelector('.mv-col.act') || document.getElementById('inner'));
  if (!target) return;
  var r = target.getBoundingClientRect();
  var lx = r.left - ir.left, ly = r.top - ir.top, lw = Math.max(100, r.width), lh = Math.max(100, r.height);
  var sc = Math.max(0.28, Math.min(1.0, Math.min((st.clientWidth - 28) / lw, (st.clientHeight - 28) / lh)));
  cam = { scale: sc, x: st.clientWidth * 0.5 - (lx + lw * 0.5) * sc, y: st.clientHeight * 0.48 - (ly + lh * 0.5) * sc };
  applyCam();
}
function render() {
  renderPresetBar();
  var root = document.getElementById('root');
  root.innerHTML = '';
  var specs = [];
  root.appendChild(buildSubtree(rootNode, specs));
  document.getElementById('cam').style.transform = 'translate3d(0,0,0) scale(1)';
  drawCurves(specs);
  recenter();

  var col = curCol();
  var fs = framesOf(col.beats[col.activeIdx]);
  var hasB = col.beats[col.activeIdx] && col.beats[col.activeIdx].type !== 'checkpoint' && beforeTokens(col, col.activeIdx, col.frameIdx);
  var atEnd = col.activeIdx >= col.beats.length - 1 && col.frameIdx >= fs.length - 1 && (!hasB || col.isRevealed);
  document.getElementById('btn-back-parent').style.display = navPath.length > 1 ? 'block' : 'none';
  document.getElementById('map-btn').style.display = registry.size > 1 ? 'block' : 'none';
  document.getElementById('map-btn').className = 'mv-map-btn' + (isOverview ? ' ov' : '');
  document.getElementById('map-btn').textContent = isOverview ? '🎯 Focus' : '🗺️ Map';
  var nb = document.getElementById('btn-next');
  nb.disabled = atEnd && navPath.length === 1;
  nb.textContent = (hasB && !col.isRevealed) ? 'Next →' : (atEnd ? (navPath.length > 1 ? '✓ Plug Back →' : '✓ Done') : 'Next Step →');

  var hdrTitle = document.getElementById('hdr-title');
  var hdrCrumbs = document.getElementById('hdr-crumbs');
  if (navPath.length > 1) {
    hdrTitle.style.display = 'none'; hdrCrumbs.style.display = 'flex'; hdrCrumbs.innerHTML = '';
    navPath.forEach(function(cid, i) {
      if (i > 0) { var sp = document.createElement('span'); sp.textContent = '›'; sp.style.color = '#fbbf24'; hdrCrumbs.appendChild(sp); }
      var c = registry.get(cid);
      var b = document.createElement('button'); b.className = 'mv-crumb' + (i === navPath.length - 1 ? ' curr' : '');
      b.textContent = i === 0 ? 'Main' : (c ? c.title : 'Detail');
      b.onclick = function() { if (i < navPath.length - 1) { navPath = navPath.slice(0, i + 1); isOverview = false; render(); } };
      hdrCrumbs.appendChild(b);
    });
  } else {
    hdrTitle.style.display = 'block'; hdrTitle.textContent = lesson ? lesson.title : 'Math Canvas'; hdrCrumbs.style.display = 'none';
  }
}
function openBranch(col, bIdx, fIdx, fr) {
  var key = bIdx + ':' + fIdx;
  var ch = col.children.get(key);
  if (!ch) {
    ch = makeCol(fr.detail.title || fr.label, fr.detail.beats, col.id, bIdx, fIdx);
    col.children.set(key, ch);
  }
  navPath = pathTo(ch.id); isOverview = false; render();
}
function goParent() {
  if (navPath.length <= 1) return;
  var c = curCol();
  if (c.activeIdx >= c.beats.length - 1) c.done = true;
  navPath.pop(); isOverview = false; render();
}
function nextStep() {
  isOverview = false; var col = curCol();
  var b = col.beats[col.activeIdx]; var fs = framesOf(b);
  var hasB = b && b.type !== 'checkpoint' && beforeTokens(col, col.activeIdx, col.frameIdx);
  if (hasB && !col.isRevealed) { col.isRevealed = true; render(); return; }
  if (col.frameIdx < fs.length - 1) { col.frameIdx++; col.isRevealed = false; render(); return; }
  if (col.activeIdx < col.beats.length - 1) { col.activeIdx++; col.frameIdx = 0; col.isRevealed = col.beats[col.activeIdx].type === 'checkpoint'; render(); return; }
  if (navPath.length > 1) goParent();
}
function prevStep() {
  isOverview = false; var col = curCol();
  var b = col.beats[col.activeIdx];
  var hasB = b && b.type !== 'checkpoint' && beforeTokens(col, col.activeIdx, col.frameIdx);
  if (hasB && col.isRevealed) { col.isRevealed = false; render(); return; }
  if (col.frameIdx > 0) { col.frameIdx--; col.isRevealed = true; render(); return; }
  if (col.activeIdx > 1) { col.activeIdx--; col.frameIdx = Math.max(0, framesOf(col.beats[col.activeIdx]).length - 1); col.isRevealed = true; render(); return; }
  if (navPath.length > 1) goParent();
}
function toggleMap() { isOverview = !isOverview; render(); }
function toggleTemp() { tempOpen = !tempOpen; renderPresetBar(); }
function zoomBy(f) {
  var st = document.getElementById('stage');
  var cx = st.clientWidth * 0.5, cy = st.clientHeight * 0.5;
  var ns = Math.max(0.25, Math.min(1.6, cam.scale * f));
  var wx = (cx - cam.x) / cam.scale, wy = (cy - cam.y) / cam.scale;
  cam = { scale: ns, x: cx - wx * ns, y: cy - wy * ns }; applyCam();
}
function resetAll() { if (lesson) loadLesson(lesson); }
function closePaste() { document.getElementById('paste-modal').style.display = 'none'; }
function loadPasted() {
  try {
    var obj = JSON.parse(document.getElementById('paste-ta').value);
    if (!obj || !Array.isArray(obj.beats) || !obj.beats.length) throw new Error('Missing beats array');
    activeKey = 'custom'; tempOpen = false; closePaste(); loadLesson(obj);
  } catch (e) { document.getElementById('paste-err').textContent = e.message; }
}
(function() {
  var st = document.getElementById('stage');
  var pts = new Map(), bx = 0, by = 0, sx = 0, sy = 0, pd = 0, ps = 1;
  st.addEventListener('pointerdown', function(e) {
    if (e.target.closest('button, input')) return;
    pts.set(e.pointerId, { x:e.clientX, y:e.clientY });
    if (pts.size === 1) { sx = e.clientX; sy = e.clientY; bx = cam.x; by = cam.y; }
    else if (pts.size === 2) {
      var a = Array.from(pts.values());
      pd = Math.hypot(a[1].x - a[0].x, a[1].y - a[0].y) || 1; ps = cam.scale;
    }
  });
  st.addEventListener('pointermove', function(e) {
    if (!pts.has(e.pointerId)) return;
    pts.set(e.pointerId, { x:e.clientX, y:e.clientY });
    if (pts.size === 1) { cam.x = bx + (e.clientX - sx); cam.y = by + (e.clientY - sy); applyCam(); }
    else if (pts.size === 2) {
      var a = Array.from(pts.values());
      var d = Math.hypot(a[1].x - a[0].x, a[1].y - a[0].y) || 1;
      cam.scale = Math.max(0.25, Math.min(1.6, ps * (d / pd))); applyCam();
    }
  });
  st.addEventListener('pointerup', function(e) { pts.delete(e.pointerId); });
  st.addEventListener('pointercancel', function(e) { pts.delete(e.pointerId); });
  loadLesson(PRESETS[0].data);
})();
</script>
</body>
</html>
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MathVisualizerScreen(onClose: () -> Unit) {
    val htmlDoc = remember { buildMathChalkboardHtml() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler { onClose() }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05060B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onClose() {
                                    post { onClose() }
                                }
                            },
                            "MathBridge"
                        )
                        loadDataWithBaseURL(null, htmlDoc, "text/html", "UTF-8", null)
                        webViewRef = this
                    }
                }
            )
        }
    }
}