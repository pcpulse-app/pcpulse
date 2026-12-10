/* ملف القضية — طبقة التعليم على الورق (قلم تحديد + دايرة) */
window.Mark = (function () {
  'use strict';
  var TOOL = 'pen';
  var PEN = 'rgba(224,169,59,.42)';
  var CIRC = 'rgba(196,52,44,.85)';

  function make(canvas, state, itemId, onChange) {
    var ctx = canvas.getContext('2d');
    var W = canvas.width, H = canvas.height;
    var scale = W / 720;
    var cur = null;
    var strokes = state.marks[itemId] || (state.marks[itemId] = []);

    function draw() {
      ctx.clearRect(0, 0, W, H);
      strokes.forEach(function (s) {
        ctx.save();
        if (s.t === 'pen') {
          ctx.strokeStyle = PEN; ctx.lineWidth = 15 * scale; ctx.lineCap = 'round'; ctx.lineJoin = 'round';
        } else {
          ctx.strokeStyle = CIRC; ctx.lineWidth = 3 * scale;
        }
        ctx.beginPath();
        if (s.t === 'pen') {
          s.p.forEach(function (pt, i) { i ? ctx.lineTo(pt[0] * scale, pt[1] * scale) : ctx.moveTo(pt[0] * scale, pt[1] * scale); });
        } else {
          var x0 = Math.min(s.a[0], s.b[0]), x1 = Math.max(s.a[0], s.b[0]);
          var y0 = Math.min(s.a[1], s.b[1]), y1 = Math.max(s.a[1], s.b[1]);
          ctx.ellipse((x0 + x1) / 2 * scale, (y0 + y1) / 2 * scale, Math.max(6, (x1 - x0) / 2 * scale), Math.max(6, (y1 - y0) / 2 * scale), 0, 0, Math.PI * 2);
        }
        ctx.stroke();
        ctx.restore();
      });
    }

    function pos(e) {
      var r = canvas.getBoundingClientRect();
      return [(e.clientX - r.left) * (720 / r.width), (e.clientY - r.top) * (960 / r.height)];
    }

    canvas.addEventListener('pointerdown', function (e) {
      if (!canvas.classList.contains('on')) return;
      canvas.setPointerCapture(e.pointerId);
      var p = pos(e);
      cur = TOOL === 'pen' ? { t: 'pen', p: [p] } : { t: 'circ', a: p, b: p };
      strokes.push(cur);
      draw();
      e.preventDefault();
    });
    canvas.addEventListener('pointermove', function (e) {
      if (!cur) return;
      var p = pos(e);
      if (cur.t === 'pen') cur.p.push(p); else cur.b = p;
      draw();
      e.preventDefault();
    });
    function end(e) {
      if (!cur) return;
      cur = null;
      draw();
      if (onChange) onChange();
    }
    canvas.addEventListener('pointerup', end);
    canvas.addEventListener('pointercancel', end);

    draw();
    return {
      setTool: function (t) { TOOL = t; canvas.classList.toggle('on', !!t); },
      clear: function () { strokes.length = 0; draw(); if (onChange) onChange(); },
      undo: function () { strokes.pop(); draw(); if (onChange) onChange(); },
      redraw: draw,
      count: function () { return strokes.length; }
    };
  }
  return { make: make };
})();
