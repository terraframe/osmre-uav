/*
 *
 */
/**
 * The Angular dev server (Vite) applies the proxy before serving its own
 * files, so the "/" catch-all below would otherwise forward index.html and
 * the dev bundles to the server (i.e. serve the files from the WAR).
 * Returning the request URL from `bypass` tells the dev server to handle it
 * itself; returning undefined proxies it.
 */
function serveFromDevServer(req) {
    const path = (req.url || "/").split("?")[0];

    const isDevServerFile =
        path === "/" ||
        path === "/index.html" ||
        path.startsWith("/@") ||            // Vite internals: /@vite/client, /@fs/..., /@id/..., /@ng/...
        path.startsWith("/assets/") ||
        path.startsWith("/media/") ||        // fonts/images referenced from styles
        path.startsWith("/node_modules/") ||
        /^\/[^/]+\.(js|mjs|css|map)$/.test(path); // main.js, polyfills.js, styles.css, chunk-*.js

    return isDevServerFile ? req.url : undefined;
}

const PROXY_CONFIG = [
    {
        context: [
            "/websocket-notifier"
        ],
        target: "wss://localhost:8443/", 
        "changeOrigin": true,       // solves CORS Error in F12, does not seem to work with ws connections
        "logLevel": "debug",        //"info": prints out in console
        "rejectUnauthorzied": true, // must be false if not specify here
        "secure": false,            // PROD must be "true", but DEV false else "UNABLE_TO_VERIFY_LEAF_SIGNATURE"
        "strictSSL": true,          // must be false if not specify here
        "withCredentials": true,     // required for Angular to send in cookie
        cookiePathRewrite: {
            "": "/",
        },
        ws: true
    },
    {
        context: [
            "/api", "/net/geoprism/images/", "/glyphs", "/session", "/file", "/cog", "/stac", "/keycloak"
        ],
        target: "https://localhost:8443/",
        "changeOrigin": true,       // solves CORS Error in F12
        "logLevel": "debug",         //"info": prints out in console
        "rejectUnauthorzied": true, // must be false if not specify here
        "secure": false,            // PROD must be "true", but DEV false else "UNABLE_TO_VERIFY_LEAF_SIGNATURE"
        "strictSSL": true,          // must be false if not specify here
        "withCredentials": true,     // required for Angular to send in cookie
        cookiePathRewrite: {
            "": "/",
        }
    },
    {
        context: [
            "/"
        ],
        bypass: serveFromDevServer,
        target: "https://localhost:8443/",
        "changeOrigin": true,       // solves CORS Error in F12
        "logLevel": "debug",         //"info": prints out in console
        "rejectUnauthorzied": true, // must be false if not specify here
        "secure": false,            // PROD must be "true", but DEV false else "UNABLE_TO_VERIFY_LEAF_SIGNATURE"
        "strictSSL": true,          // must be false if not specify here
        "withCredentials": true,     // required for Angular to send in cookie
        cookiePathRewrite: {
            "": "/",
        }
    }
]
module.exports = PROXY_CONFIG;