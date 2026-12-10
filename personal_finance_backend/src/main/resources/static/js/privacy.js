(() => {
    "use strict";

    const button = document.getElementById("privacy-toggle");
    if (!button) {
        return;
    }

    const hiddenKey = "finance-values-hidden";
    const currencyPattern = /(?:₹|[$€£¥])\s*[+\-−]?\s*[\d,.]+|[+\-−]?\s*[\d,.]+\s*%/;

    function setHidden(hidden) {
        document.body.classList.toggle("values-hidden", hidden);
        button.setAttribute("aria-pressed", String(hidden));
        button.setAttribute("aria-label", hidden ? "Show financial values" : "Hide financial values");
        button.title = hidden ? "Show financial values" : "Hide financial values";
        try {
            window.sessionStorage.setItem(hiddenKey, String(hidden));
        } catch {
            // The visual toggle still works when browser storage is unavailable.
        }
    }

    function markPrivateValues(root) {
        const candidates = [];
        if (root.nodeType === Node.ELEMENT_NODE) {
            candidates.push(root, ...root.querySelectorAll("*"));
        } else if (root.parentElement) {
            candidates.push(root.parentElement);
        }

        candidates.forEach((element) => {
            const directText = Array.from(element.childNodes)
                .filter((node) => node.nodeType === Node.TEXT_NODE)
                .map((node) => node.textContent)
                .join(" ")
                .trim();
            if (currencyPattern.test(directText)) {
                element.classList.add("privacy-sensitive");
            } else if (element.classList.contains("privacy-sensitive")) {
                element.classList.remove("privacy-sensitive");
            }
        });
    }

    let initiallyHidden = false;
    try {
        initiallyHidden = window.sessionStorage.getItem(hiddenKey) === "true";
    } catch {
        initiallyHidden = false;
    }
    markPrivateValues(document.body);
    setHidden(initiallyHidden);
    button.addEventListener("click", () => {
        setHidden(!document.body.classList.contains("values-hidden"));
    });

    const observer = new MutationObserver((mutations) => {
        mutations.forEach((mutation) => {
            if (mutation.type === "characterData") {
                markPrivateValues(mutation.target);
            } else {
                mutation.addedNodes.forEach(markPrivateValues);
            }
        });
    });
    observer.observe(document.body, { childList: true, characterData: true, subtree: true });
})();
