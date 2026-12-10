/*
 * Loaded (without defer) from the shared header, before any page script runs.
 * - Adds the CSRF token to every same-origin fetch() that changes data.
 * - Sends the user to the sign-in page when the session has expired (API answers 401).
 */
(() => {
    "use strict";

    const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS", "TRACE"]);
    const originalFetch = window.fetch.bind(window);

    function readCookie(name) {
        const prefix = `${name}=`;
        const match = document.cookie.split(";")
            .map((part) => part.trim())
            .find((part) => part.startsWith(prefix));
        return match ? decodeURIComponent(match.slice(prefix.length)) : null;
    }

    function isSameOrigin(url) {
        try {
            return new URL(url, window.location.href).origin === window.location.origin;
        } catch {
            return false;
        }
    }

    window.fetch = async (input, init) => {
        const url = typeof input === "string" || input instanceof URL ? String(input) : input.url;
        const options = { ...(init || {}) };
        const method = String(options.method || (input instanceof Request ? input.method : "GET")).toUpperCase();
        if (isSameOrigin(url) && !SAFE_METHODS.has(method)) {
            const token = readCookie("XSRF-TOKEN");
            if (token) {
                const headers = new Headers(options.headers || (input instanceof Request ? input.headers : undefined));
                headers.set("X-XSRF-TOKEN", token);
                options.headers = headers;
            }
        }
        const response = await originalFetch(input, options);
        if (response.status === 401 && isSameOrigin(url)) {
            window.location.assign("/login?expired");
        }
        return response;
    };
})();
