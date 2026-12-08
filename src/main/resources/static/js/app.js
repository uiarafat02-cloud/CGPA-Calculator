(function () {
    const STORAGE_KEY = "hstu_smart_cgpa_theme";

    function syncChartTheme(resolved) {
        if (typeof Chart === "undefined") {
            return;
        }
        const isDark = resolved === "dark";
        const textColor = isDark ? "#ebe9e2" : "#3a424d";
        const gridColor = isDark ? "rgba(235, 233, 226, 0.12)" : "rgba(0, 0, 0, 0.08)";
        Chart.defaults.color = textColor;
        Chart.defaults.borderColor = gridColor;
        Object.values(Chart.instances || {}).forEach(function (chart) {
            if (chart && chart.options && chart.options.scales) {
                Object.values(chart.options.scales).forEach(function (scale) {
                    if (scale.ticks) scale.ticks.color = textColor;
                    if (scale.grid) scale.grid.color = gridColor;
                });
            }
            if (chart) chart.update("none");
        });
    }

    function applyTheme(theme) {
        const resolved = theme === "dark" ? "dark" : "light";
        document.documentElement.setAttribute("data-bs-theme", resolved);
        const toggleLabel = document.getElementById("themeToggleText");
        if (toggleLabel) {
            toggleLabel.textContent = resolved === "dark" ? "Light Mode" : "Dark Mode";
        }
        syncChartTheme(resolved);
    }

    document.addEventListener("DOMContentLoaded", function () {
        const savedTheme = localStorage.getItem(STORAGE_KEY) || "light";
        applyTheme(savedTheme);

        const toggleBtn = document.getElementById("themeToggleBtn");
        if (toggleBtn) {
            toggleBtn.addEventListener("click", function () {
                const current = document.documentElement.getAttribute("data-bs-theme") === "dark" ? "dark" : "light";
                const next = current === "dark" ? "light" : "dark";
                localStorage.setItem(STORAGE_KEY, next);
                applyTheme(next);
            });
        }

        if (window.lucide && typeof window.lucide.createIcons === "function") {
            window.lucide.createIcons();
        }
    });
})();
