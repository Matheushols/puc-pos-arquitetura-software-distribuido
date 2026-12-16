package br.pucminas.hospeda.api.dto;

/** Section 9.8: a hypermedia link, with the method when it is not a GET. */
public record Link(String href, String method) {

    public static Link para(String href) {
        return new Link(href, null);
    }

    public static Link post(String href) {
        return new Link(href, "POST");
    }
}
