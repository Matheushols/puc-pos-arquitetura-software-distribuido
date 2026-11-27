/*
 * Streaming has a hidden dependency on JavaScript. React sends the skeleton in
 * place, then appends the real content at the end of <body> inside a
 * <div hidden id="S:n"> and swaps them with an inline script. Without
 * JavaScript the content is in the HTML (crawlers and Ctrl+U see it) but stays
 * hidden behind the skeleton.
 *
 * This rule only applies when scripting is off: it hides the skeleton and shows
 * the streamed segment. The body is a flex column, so `order` places the
 * segment between <main> and the footer, where the skeleton was, and the
 * segment takes over the growth that keeps the footer at the bottom. That holds
 * because each page streams through a single boundary at the end of <main>.
 *
 * It relies on React's markup for pending boundaries; if a React upgrade
 * changes it, JavaScript-less visitors see the skeleton again, nothing worse.
 */

const REGRA_SEM_SCRIPT = `
[data-esqueleto] { display: none !important; }
body > div[hidden]:has(> [data-trecho-transmitido]) { display: block !important; order: 1; flex: 1; }
body > main { flex: none; }
body > footer { order: 2; }
`;

export default function RevelacaoSemScript() {
  return (
    <noscript>
      <style>{REGRA_SEM_SCRIPT}</style>
    </noscript>
  );
}
