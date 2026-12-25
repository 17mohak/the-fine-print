// Builds elements. Text always goes in as text: nothing from a document or the service is ever parsed as HTML.

export function h(tag, attributes, ...children) {
  const e = document.createElement(tag);
  for (const [name, value] of Object.entries(attributes ?? {})) {
    if (value == null || value === false) continue;
    if (name.startsWith('on')) e.addEventListener(name.slice(2), value);
    else e.setAttribute(name, value === true ? '' : value);
  }
  e.append(...children.flat(3).filter(c => c != null && c !== false && c !== ''));
  return e;
}

export const show = (parent, ...children) => parent.replaceChildren(...children.flat(3).filter(Boolean));

let clear;
/** Tells people who listen instead of look. */
export function announce(text) {
  const place = document.getElementById('announce');
  place.textContent = '';
  clearTimeout(clear);
  clear = setTimeout(() => { place.textContent = text; }, 60);
}

export const count = (n, one, many = one + 's') => `${n.toLocaleString('en-IN')} ${n === 1 ? one : many}`;
export const pages = (from, to) => (from === to ? `page ${from}` : `pages ${from} to ${to}`);
export const clock = date => new Date(date).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit' });
export const size = bytes => (bytes < 1e6 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : `${(bytes / 1048576).toFixed(1)} MB`);
/** Scrolls gently, or at once for people who asked for less motion. */
export function reveal(element, block = 'start') {
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  element?.scrollIntoView({ block, behavior: still ? 'instant' : 'smooth' });
}
/** Devanagari text is marked as Hindi, so that it is read aloud and set correctly. */
export const language = text => (/[\u0900-\u097F]/.test(text) ? 'hi' : null);

export function icon(path) {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 20 20');
  svg.setAttribute('width', '20');
  svg.setAttribute('height', '20');
  svg.setAttribute('aria-hidden', 'true');
  const line = document.createElementNS(ns, 'path');
  line.setAttribute('d', path);
  line.setAttribute('fill', 'none');
  line.setAttribute('stroke', 'currentColor');
  line.setAttribute('stroke-width', '2');
  svg.append(line);
  return svg;
}
