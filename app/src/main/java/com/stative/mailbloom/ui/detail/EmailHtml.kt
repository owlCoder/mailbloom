package com.stative.mailbloom.ui.detail

/** Image and style references that would make the message phone home when rendered. */
private val remoteContent = Regex(
    """<img[^>]+?src\s*=\s*["']?\s*(https?:)?//|url\(\s*["']?\s*(https?:)?//|<[a-z]+[^>]+?background\s*=\s*["']?\s*https?:|<link[^>]+?href\s*=\s*["']?\s*(https?:)?//""",
    RegexOption.IGNORE_CASE,
)

internal fun hasRemoteContent(html: String): Boolean = remoteContent.containsMatchIn(html)

private fun hex(argb: Int): String = "#%06X".format(0xFFFFFF and argb)

/**
 * Wraps untrusted email HTML so it fits a phone and follows the theme. The content security
 * policy is a second barrier behind the WebView settings: no scripts, frames or form posts,
 * and no remote resources unless [allowRemote].
 *
 * Deliberately no `color-scheme` declaration: it would tell WebView the page handles dark
 * mode itself and switch its darkening off.
 */
internal fun wrapEmailHtml(bodyHtml: String, background: Int, text: Int, link: Int, allowRemote: Boolean): String {
    val sources = if (allowRemote) "data: cid: http: https:" else "data: cid:"
    val styles = if (allowRemote) "'unsafe-inline' http: https:" else "'unsafe-inline'"
    return """
        <html>
        <head>
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src $sources; style-src $styles; font-src $sources; form-action 'none'; base-uri 'none'">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
            html, body {
                background: ${hex(background)} !important;
                color: ${hex(text)} !important;
                margin: 0;
                padding: 0;
                overflow-wrap: anywhere;
            }
            body { font-size: 15px; line-height: 1.5; }
            a { color: ${hex(link)}; }
            img, video { max-width: 100% !important; height: auto !important; }
            table { max-width: 100% !important; }
            pre { white-space: pre-wrap; }
            blockquote { margin: 8px 0 8px 12px; padding-left: 10px; border-left: 2px solid #88888866; }
        </style>
        </head>
        <body>$bodyHtml</body>
        </html>
    """.trimIndent()
}
