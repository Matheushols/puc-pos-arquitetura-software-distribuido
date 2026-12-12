// Section 18: HTMX requests carry the CSRF token in a header, read from the page's meta tags.
document.addEventListener("htmx:configRequest", function (evento) {
    var token = document.querySelector('meta[name="csrf-token"]');
    var cabecalho = document.querySelector('meta[name="csrf-header"]');
    if (token && cabecalho) {
        evento.detail.headers[cabecalho.content] = token.content;
    }
});

// Clears the alert area before each HTMX request, so an old error does not stay on screen.
document.addEventListener("htmx:beforeRequest", function () {
    var avisos = document.getElementById("avisos");
    if (avisos) {
        avisos.innerHTML = "";
    }
});
