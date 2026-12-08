(() => {
    "use strict";

    const DAILY_CALORIE_REF = 2000;

    const state = {
        meals: [],
        stats: null,
        activeMealId: null,
        modalMealId: null,
        selectedFile: null,
        macroScope: "today", // "today" | "total"
        isAnalyzing: false
    };

    const el = {};

    document.addEventListener("DOMContentLoaded", () => {
        cacheDom();
        bindEvents();
        loadDashboard();
    });

    function cacheDom() {
        el.dropzone = document.getElementById("dropzone");
        el.fileInput = document.getElementById("fileInput");
        el.previewImg = document.getElementById("previewImg");
        el.changePhotoBtn = document.getElementById("changePhotoBtn");
        el.analyzeBtn = document.getElementById("analyzeBtn");
        el.uploadHint = document.getElementById("uploadMetaNote");

        el.resultCard = document.getElementById("resultCard");
        el.resultEmpty = document.getElementById("resultEmpty");
        el.resultContent = document.getElementById("resultContent");

        el.statTodayCalories = document.getElementById("statTodayCalories");
        el.statTodayMeals = document.getElementById("statTodayMeals");
        el.statTodayGoalPct = document.getElementById("statTodayGoalPct");
        el.statAvgCalories = document.getElementById("statAvgCalories");
        el.statTotalMeals = document.getElementById("statTotalMeals");
        el.statTotalCalories = document.getElementById("statTotalCalories");

        el.macroSegPro = document.getElementById("macroSegPro");
        el.macroSegCar = document.getElementById("macroSegCar");
        el.macroSegFat = document.getElementById("macroSegFat");
        el.statMacroPro = document.getElementById("statMacroPro");
        el.statMacroCar = document.getElementById("statMacroCar");
        el.statMacroFat = document.getElementById("statMacroFat");
        el.macroScopeBtns = document.querySelectorAll("[data-macro-scope]");

        el.chartContainer = document.getElementById("chartContainer");
        el.chartTooltip = document.getElementById("chartTooltip");
        el.historyGrid = document.getElementById("historyGrid");
        el.historyCount = document.getElementById("historyCount");

        el.modalBackdrop = document.getElementById("mealModalBackdrop");
        el.modalCloseBtn = document.getElementById("mealModalClose");
        el.modalHeroImg = document.getElementById("modalHeroImg");
        el.modalBody = document.getElementById("modalBody");

        el.toastContainer = document.getElementById("toastContainer");
        el.navLinks = document.querySelectorAll(".nav-link[href^='#']");
    }

    function bindEvents() {
        // Click dropzone -> open file picker
        el.dropzone.addEventListener("click", (e) => {
            if (state.isAnalyzing || e.target.closest("#changePhotoBtn")) return;
            el.fileInput.click();
        });

        el.changePhotoBtn.addEventListener("click", (e) => {
            e.stopPropagation();
            if (!state.isAnalyzing) el.fileInput.click();
        });

        el.fileInput.addEventListener("change", (e) => {
            const file = e.target.files && e.target.files[0];
            if (file) handleFileSelection(file);
        });

        // Drag & drop
        ["dragenter", "dragover"].forEach((evt) => {
            el.dropzone.addEventListener(evt, (e) => {
                e.preventDefault();
                e.stopPropagation();
                if (!state.isAnalyzing) el.dropzone.classList.add("is-dragover");
            });
        });

        ["dragleave", "drop"].forEach((evt) => {
            el.dropzone.addEventListener(evt, (e) => {
                e.preventDefault();
                e.stopPropagation();
                el.dropzone.classList.remove("is-dragover");
            });
        });

        el.dropzone.addEventListener("drop", (e) => {
            if (state.isAnalyzing) return;
            const file = e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files[0];
            if (file) handleFileSelection(file);
        });

        // Analyze button
        el.analyzeBtn.addEventListener("click", analyzeSelectedImage);

        // Macro scope toggle (Aujourd'hui / Total)
        el.macroScopeBtns.forEach((btn) => {
            btn.addEventListener("click", () => {
                state.macroScope = btn.dataset.macroScope;
                el.macroScopeBtns.forEach((b) => b.classList.toggle("active", b === btn));
                renderStats();
            });
        });

        // Modal closing
        el.modalCloseBtn.addEventListener("click", closeMealModal);
        el.modalBackdrop.addEventListener("click", (e) => {
            if (e.target === el.modalBackdrop) closeMealModal();
        });
        document.addEventListener("keydown", (e) => {
            if (e.key === "Escape" && el.modalBackdrop.classList.contains("is-open")) {
                closeMealModal();
            }
        });

        // Smooth scroll-spy on navbar
        window.addEventListener("scroll", updateActiveNavLink, { passive: true });
    }

    function handleFileSelection(file) {
        const validTypes = ["image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif"];
        if (!validTypes.includes(file.type.toLowerCase())) {
            showToast("Format non supporté. Utilisez JPEG, PNG, WEBP ou GIF.", true);
            return;
        }
        if (file.size > 10 * 1024 * 1024) {
            showToast("L'image dépasse la limite de 10 Mo.", true);
            return;
        }

        state.selectedFile = file;
        const objectUrl = URL.createObjectURL(file);
        el.previewImg.src = objectUrl;
        el.dropzone.classList.add("has-preview");
        el.analyzeBtn.disabled = false;
        el.uploadHint.textContent = `${file.name} · ${(file.size / (1024 * 1024)).toFixed(2)} Mo`;
    }

    async function loadDashboard() {
        try {
            const [mealsRes, statsRes] = await Promise.all([
                fetch("/api/meals"),
                fetch("/api/meals/stats")
            ]);

            if (!mealsRes.ok || !statsRes.ok) {
                throw new Error("Impossible de charger les données depuis le serveur.");
            }

            state.meals = await mealsRes.json();
            state.stats = await statsRes.json();

            if (!state.activeMealId && state.meals.length > 0) {
                state.activeMealId = state.meals[0].id;
            } else if (state.activeMealId && !state.meals.some((m) => m.id === state.activeMealId)) {
                state.activeMealId = state.meals.length > 0 ? state.meals[0].id : null;
            }

            renderActiveResult();
            renderStats();
            renderHistory();
        } catch (err) {
            console.error(err);
            showToast(err.message || "Erreur de chargement.", true);
        }
    }

    async function analyzeSelectedImage() {
        if (!state.selectedFile || state.isAnalyzing) return;

        state.isAnalyzing = true;
        el.analyzeBtn.disabled = true;
        el.analyzeBtn.innerHTML = `<span class="spinner-sm"></span> Analyse en cours...`;
        el.dropzone.classList.add("is-scanning");
        el.resultCard.classList.add("is-loading");

        try {
            const formData = new FormData();
            formData.append("image", state.selectedFile);

            const response = await fetch("/api/meals/analyze", {
                method: "POST",
                body: formData
            });

            const payload = await safeJson(response);
            if (!response.ok) {
                throw new Error(payload?.message || "Erreur lors de l'analyse de l'image.");
            }

            state.activeMealId = payload.id;
            await loadDashboard();
            showToast(`Plat identifié : ${payload.dishName} (${payload.calories} kcal)`);
        } catch (err) {
            console.error(err);
            showToast(err.message || "Échec de l'analyse IA.", true);
        } finally {
            state.isAnalyzing = false;
            el.dropzone.classList.remove("is-scanning");
            el.resultCard.classList.remove("is-loading");
            el.analyzeBtn.disabled = !state.selectedFile;
            el.analyzeBtn.innerHTML = `Analyser mon assiette`;
        }
    }

    async function submitCorrection(mealId, feedback, submitBtn) {
        const trimmed = (feedback || "").trim();
        if (!trimmed) {
            showToast("Veuillez décrire votre correction avant d'envoyer.", true);
            return;
        }

        const originalLabel = submitBtn.innerHTML;
        submitBtn.disabled = true;
        submitBtn.innerHTML = `<span class="spinner-sm"></span> Réanalyse...`;

        try {
            const response = await fetch(`/api/meals/${mealId}/correct`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ feedback: trimmed })
            });

            const payload = await safeJson(response);
            if (!response.ok) {
                throw new Error(payload?.message || "Impossible de corriger l'analyse.");
            }

            state.activeMealId = payload.id;
            await loadDashboard();

            if (state.modalMealId === mealId) {
                renderModalContent(payload);
            }

            showToast(`Analyse mise à jour : ${payload.dishName} (${payload.calories} kcal)`);
        } catch (err) {
            console.error(err);
            showToast(err.message || "Erreur lors de la correction.", true);
        } finally {
            submitBtn.disabled = false;
            submitBtn.innerHTML = originalLabel;
        }
    }

    async function deleteMeal(mealId) {
        try {
            const response = await fetch(`/api/meals/${mealId}`, { method: "DELETE" });
            if (!response.ok) {
                const payload = await safeJson(response);
                throw new Error(payload?.message || "Erreur lors de la suppression.");
            }
            if (state.modalMealId === mealId) closeMealModal();
            await loadDashboard();
            showToast("Repas supprimé de l'historique.");
        } catch (err) {
            console.error(err);
            showToast(err.message || "Impossible de supprimer ce repas.", true);
        }
    }

    /* ======================================================================
       Render: Apple Health Result Card (used in Hero & Modal)
       ====================================================================== */

    function renderActiveResult() {
        const meal = state.meals.find((m) => m.id === state.activeMealId);
        if (!meal) {
            el.resultEmpty.style.display = "flex";
            el.resultContent.style.display = "none";
            el.resultContent.innerHTML = "";
            return;
        }

        el.resultEmpty.style.display = "none";
        el.resultContent.style.display = "flex";
        el.resultContent.innerHTML = buildMealDetailMarkup(meal, "hero");
        wireMealDetailInteractions(el.resultContent, meal, "hero");
        animateProgressBars(el.resultContent);
    }

    function buildMealDetailMarkup(meal, context) {
        const p = Number(meal.proteins || 0);
        const c = Number(meal.carbohydrates || 0);
        const f = Number(meal.fats || 0);

        // Caloric contribution for Apple Health macro distribution
        const pKcal = p * 4;
        const cKcal = c * 4;
        const fKcal = f * 9;
        const totalMacroKcal = Math.max(1, pKcal + cKcal + fKcal);

        const pPct = Math.round((pKcal / totalMacroKcal) * 100);
        const cPct = Math.round((cKcal / totalMacroKcal) * 100);
        const fPct = Math.max(0, 100 - pPct - cPct);

        // SVG multi-segment donut ring (radius 27, circumference ~169.65)
        const radius = 27;
        const circ = 2 * Math.PI * radius;
        const pLen = (pKcal / totalMacroKcal) * circ;
        const cLen = (cKcal / totalMacroKcal) * circ;
        const fLen = (fKcal / totalMacroKcal) * circ;

        const correctedBadge = meal.isCorrected
            ? `<span class="badge-corrected">✓ Corrigé</span>`
            : "";

        const feedbackHtml = meal.userFeedback
            ? `<div class="ai-notes-box" style="background: rgba(255, 149, 0, 0.08);">
                    <strong style="color: #B25E00;">Votre précision prise en compte</strong>
                    ${escapeHtml(meal.userFeedback)}
               </div>`
            : "";

        const revisions = Array.isArray(meal.analysisHistory) ? meal.analysisHistory : [];
        const revisionsHtml = revisions.length > 1
            ? `<details class="revisions-details">
                    <summary>Historique des révisions (${revisions.length}) ▾</summary>
                    <div class="revisions-list">
                        ${revisions.map((rev) => `
                            <div class="revision-item tabular">
                                <strong>#${rev.revisionNumber} · ${escapeHtml(rev.dishName)} — ${rev.calories} kcal</strong>
                                <small>P ${formatNum(rev.proteins)}g · G ${formatNum(rev.carbohydrates)}g · L ${formatNum(rev.fats)}g</small>
                                ${rev.userFeedback ? `<small>Correction : « ${escapeHtml(rev.userFeedback)} »</small>` : ""}
                            </div>
                        `).join("")}
                    </div>
               </details>`
            : "";

        return `
            <div class="result-header">
                <div>
                    <div class="card-kicker">${context === "hero" ? "Dernière analyse" : "Détail du repas"}</div>
                    <h3 class="result-dish-title">${escapeHtml(meal.dishName)}</h3>
                    <div class="result-date">${formatDateTime(meal.createdAt)}</div>
                </div>
                ${correctedBadge}
            </div>

            <div class="calories-hero">
                <div>
                    <div class="calories-label">Énergie estimée</div>
                    <div class="calories-value-row tabular">
                        <span class="calories-number">${meal.calories}</span>
                        <span class="calories-unit">kcal</span>
                    </div>
                </div>
                <div class="ring-wrap" title="Répartition calorique P / G / L">
                    <svg viewBox="0 0 68 68" aria-hidden="true">
                        <circle cx="34" cy="34" r="${radius}" fill="none" stroke="#E5E5EA" stroke-width="7"></circle>
                        <circle cx="34" cy="34" r="${radius}" fill="none" stroke="#007AFF" stroke-width="7"
                                stroke-dasharray="${pLen.toFixed(1)} ${circ.toFixed(1)}"
                                stroke-dashoffset="0" stroke-linecap="butt"></circle>
                        <circle cx="34" cy="34" r="${radius}" fill="none" stroke="#34C759" stroke-width="7"
                                stroke-dasharray="${cLen.toFixed(1)} ${circ.toFixed(1)}"
                                stroke-dashoffset="${(-pLen).toFixed(1)}" stroke-linecap="butt"></circle>
                        <circle cx="34" cy="34" r="${radius}" fill="none" stroke="#FF9500" stroke-width="7"
                                stroke-dasharray="${fLen.toFixed(1)} ${circ.toFixed(1)}"
                                stroke-dashoffset="${(-(pLen + cLen)).toFixed(1)}" stroke-linecap="butt"></circle>
                    </svg>
                    <div class="ring-center-label">Macros</div>
                </div>
            </div>

            <div class="macros-stack tabular">
                <div class="macro-row">
                    <div class="macro-row-top">
                        <span class="macro-name"><span class="macro-dot proteins"></span>Protéines</span>
                        <span><span class="macro-grams">${formatNum(p)} g</span><span class="macro-pct">${pPct}%</span></span>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill proteins" data-target-width="${pPct}%"></div>
                    </div>
                </div>

                <div class="macro-row">
                    <div class="macro-row-top">
                        <span class="macro-name"><span class="macro-dot carbs"></span>Glucides</span>
                        <span><span class="macro-grams">${formatNum(c)} g</span><span class="macro-pct">${cPct}%</span></span>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill carbs" data-target-width="${cPct}%"></div>
                    </div>
                </div>

                <div class="macro-row">
                    <div class="macro-row-top">
                        <span class="macro-name"><span class="macro-dot fats"></span>Lipides</span>
                        <span><span class="macro-grams">${formatNum(f)} g</span><span class="macro-pct">${fPct}%</span></span>
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill fats" data-target-width="${fPct}%"></div>
                    </div>
                </div>
            </div>

            ${meal.aiAnalysisNotes ? `
                <div class="ai-notes-box">
                    <strong>Notes de l'IA</strong>
                    ${escapeHtml(meal.aiAnalysisNotes)}
                </div>
            ` : ""}

            ${feedbackHtml}

            <div class="correction-section">
                <div class="correction-toolbar">
                    <button type="button" class="btn btn-soft js-toggle-correction">
                        ✎ Corriger l'analyse
                    </button>
                    ${revisionsHtml}
                </div>

                <div class="correction-drawer js-correction-drawer">
                    <form class="correction-form-box js-correction-form">
                        <textarea class="apple-input js-correction-input" rows="2" required
                                  placeholder="Ex : Ce n'est pas du poulet mais du tofu, et il y a environ 150g de riz basmati..."></textarea>
                        <div class="correction-submit-row">
                            <button type="button" class="btn btn-soft js-cancel-correction">Annuler</button>
                            <button type="submit" class="btn btn-accent js-submit-correction">Relancer l'IA</button>
                        </div>
                    </form>
                </div>
            </div>
        `;
    }

    function wireMealDetailInteractions(container, meal, context) {
        const toggleBtn = container.querySelector(".js-toggle-correction");
        const cancelBtn = container.querySelector(".js-cancel-correction");
        const drawer = container.querySelector(".js-correction-drawer");
        const form = container.querySelector(".js-correction-form");
        const input = container.querySelector(".js-correction-input");
        const submitBtn = container.querySelector(".js-submit-correction");

        if (toggleBtn && drawer) {
            toggleBtn.addEventListener("click", () => {
                const opening = !drawer.classList.contains("is-open");
                drawer.classList.toggle("is-open", opening);
                if (opening) setTimeout(() => input.focus(), 180);
            });
        }

        if (cancelBtn && drawer) {
            cancelBtn.addEventListener("click", () => {
                drawer.classList.remove("is-open");
                input.value = "";
            });
        }

        if (form) {
            form.addEventListener("submit", async (e) => {
                e.preventDefault();
                await submitCorrection(meal.id, input.value, submitBtn);
            });
        }

        if (context === "modal") {
            const deleteBtn = container.querySelector(".js-delete-meal");
            if (deleteBtn) {
                deleteBtn.addEventListener("click", () => {
                    if (window.confirm(`Supprimer « ${meal.dishName} » de votre historique ?`)) {
                        deleteMeal(meal.id);
                    }
                });
            }
        }
    }

    function animateProgressBars(container) {
        requestAnimationFrame(() => {
            container.querySelectorAll(".progress-fill[data-target-width]").forEach((bar) => {
                bar.style.width = bar.dataset.targetWidth;
            });
        });
    }

    /* ======================================================================
       Render: Bento Statistics & Apple Health SVG Chart
       ====================================================================== */

    function renderStats() {
        const stats = state.stats;
        if (!stats) return;

        const todayKey = getLocalDateIso(new Date());
        const todayEntry = (stats.dailyBreakdown || []).find((d) => d.date === todayKey);

        const todayKcal = todayEntry ? todayEntry.totalCalories : 0;
        const todayMeals = todayEntry ? todayEntry.mealCount : 0;
        const goalPct = Math.round((todayKcal / DAILY_CALORIE_REF) * 100);

        el.statTodayCalories.textContent = todayKcal.toLocaleString("fr-FR");
        el.statTodayMeals.textContent = todayMeals === 0
            ? "Aucun repas aujourd'hui"
            : `${todayMeals} repas enregistré${todayMeals > 1 ? "s" : ""}`;
        el.statTodayGoalPct.textContent = `${goalPct}% d'un repère de ${DAILY_CALORIE_REF} kcal`;

        el.statAvgCalories.textContent = Math.round(stats.averageDailyCalories || 0).toLocaleString("fr-FR");
        el.statTotalMeals.textContent = `${stats.totalMeals} repas au total`;
        el.statTotalCalories.textContent = `${(stats.totalCalories || 0).toLocaleString("fr-FR")} kcal cumulées`;

        // Macros breakdown (today vs total)
        const pro = state.macroScope === "today" ? (todayEntry?.totalProteins || 0) : (stats.totalProteins || 0);
        const car = state.macroScope === "today" ? (todayEntry?.totalCarbohydrates || 0) : (stats.totalCarbohydrates || 0);
        const fat = state.macroScope === "today" ? (todayEntry?.totalFats || 0) : (stats.totalFats || 0);
        const sum = pro + car + fat;

        const proW = sum > 0 ? (pro / sum) * 100 : 33.3;
        const carW = sum > 0 ? (car / sum) * 100 : 33.3;
        const fatW = sum > 0 ? (fat / sum) * 100 : 33.4;

        el.macroSegPro.style.width = `${proW.toFixed(1)}%`;
        el.macroSegCar.style.width = `${carW.toFixed(1)}%`;
        el.macroSegFat.style.width = `${fatW.toFixed(1)}%`;

        el.statMacroPro.textContent = `${formatNum(pro)} g`;
        el.statMacroCar.textContent = `${formatNum(car)} g`;
        el.statMacroFat.textContent = `${formatNum(fat)} g`;

        renderEvolutionChart(stats.dailyBreakdown || []);
    }

    function renderEvolutionChart(dailyBreakdown) {
        if (!dailyBreakdown.length) {
            el.chartContainer.innerHTML = `<div class="chart-empty">Téléversez votre premier repas pour visualiser l'évolution de vos calories jour par jour.</div>`;
            return;
        }

        // Chronological order (oldest -> newest), keep up to 14 latest days
        const series = [...dailyBreakdown].reverse().slice(-14);
        const maxVal = Math.max(500, ...series.map((d) => d.totalCalories)) * 1.15;

        const svgW = 860;
        const svgH = 220;
        const padLeft = 48;
        const padRight = 18;
        const padTop = 18;
        const padBottom = 34;
        const plotW = svgW - padLeft - padRight;
        const plotH = svgH - padTop - padBottom;

        // Horizontal gridlines (4 steps)
        const gridSteps = [0, 0.33, 0.66, 1];
        const gridSvg = gridSteps.map((ratio) => {
            const y = padTop + plotH * (1 - ratio);
            const labelVal = Math.round(maxVal * ratio);
            return `
                <line x1="${padLeft}" y1="${y.toFixed(1)}" x2="${svgW - padRight}" y2="${y.toFixed(1)}"
                      stroke="rgba(0,0,0,0.06)" stroke-dasharray="${ratio === 0 ? "0" : "4 4"}" />
                <text x="${padLeft - 10}" y="${(y + 4).toFixed(1)}" text-anchor="end"
                      fill="#86868B" font-size="11" font-family="inherit">${labelVal}</text>
            `;
        }).join("");

        const slotW = plotW / series.length;
        const barW = Math.min(44, Math.max(16, slotW * 0.46));

        const barsSvg = series.map((day, idx) => {
            const barH = Math.max(6, (day.totalCalories / maxVal) * plotH);
            const x = padLeft + idx * slotW + (slotW - barW) / 2;
            const y = padTop + plotH - barH;
            const cx = x + barW / 2;

            return `
                <g class="chart-bar-group" data-idx="${idx}">
                    <rect class="chart-bar"
                          x="${x.toFixed(1)}" y="${y.toFixed(1)}"
                          width="${barW.toFixed(1)}" height="${barH.toFixed(1)}"
                          rx="8" ry="8" fill="url(#calBarGrad)"></rect>
                    <text x="${cx.toFixed(1)}" y="${svgH - 10}" text-anchor="middle"
                          fill="#86868B" font-size="11" font-weight="500">${formatShortDate(day.date)}</text>
                </g>
            `;
        }).join("");

        el.chartContainer.innerHTML = `
            <svg class="chart-svg" viewBox="0 0 ${svgW} ${svgH}" preserveAspectRatio="none" role="img" aria-label="Évolution journalière des calories">
                <defs>
                    <linearGradient id="calBarGrad" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stop-color="#FF6B35" />
                        <stop offset="100%" stop-color="#FF9500" stop-opacity="0.82" />
                    </linearGradient>
                </defs>
                ${gridSvg}
                ${barsSvg}
            </svg>
        `;

        // Interactive hover tooltip
        const groups = el.chartContainer.querySelectorAll(".chart-bar-group");
        groups.forEach((group) => {
            const day = series[Number(group.dataset.idx)];
            const rect = group.querySelector("rect");

            group.addEventListener("mouseenter", () => {
                const wrapRect = el.chartContainer.getBoundingClientRect();
                const barRect = rect.getBoundingClientRect();
                const left = barRect.left - wrapRect.left + barRect.width / 2;
                const top = barRect.top - wrapRect.top - 10;

                el.chartTooltip.innerHTML = `
                    <strong>${formatFullDate(day.date)}</strong><br>
                    ${day.totalCalories} kcal · ${day.mealCount} repas<br>
                    <span style="opacity:0.8">P ${formatNum(day.totalProteins)}g · G ${formatNum(day.totalCarbohydrates)}g · L ${formatNum(day.totalFats)}g</span>
                `;
                el.chartTooltip.style.left = `${left}px`;
                el.chartTooltip.style.top = `${Math.max(54, top)}px`;
                el.chartTooltip.classList.add("visible");
            });

            group.addEventListener("mouseleave", () => {
                el.chartTooltip.classList.remove("visible");
            });
        });
    }

    /* ======================================================================
       Render: Meal History Gallery & Detail Modal
       ====================================================================== */

    function renderHistory() {
        const meals = state.meals;
        el.historyCount.textContent = `${meals.length} plat${meals.length > 1 ? "s" : ""}`;

        if (!meals.length) {
            el.historyGrid.innerHTML = `
                <div class="history-empty" style="grid-column: 1 / -1;">
                    <p style="font-size: 1rem; font-weight: 600; color: var(--text-primary); margin-bottom: 0.3rem;">
                        Votre journal nutritionnel est vide
                    </p>
                    <p>Glissez la photo de votre prochain repas en haut de la page pour démarrer votre suivi.</p>
                </div>
            `;
            return;
        }

        el.historyGrid.innerHTML = meals.map((meal) => `
            <article class="meal-gallery-card" data-meal-id="${meal.id}" tabindex="0" role="button" aria-label="Voir le détail de ${escapeHtml(meal.dishName)}">
                <div class="meal-thumb-wrap">
                    <img class="meal-thumb" src="${escapeHtml(meal.imageUrl)}" alt="${escapeHtml(meal.dishName)}" loading="lazy">
                    <div class="thumb-kcal-pill tabular"><span>${meal.calories}</span> kcal</div>
                    ${meal.isCorrected ? `<div class="thumb-corrected-pill">Corrigé</div>` : ""}
                </div>
                <div class="meal-card-content">
                    <h3 class="meal-card-title">${escapeHtml(meal.dishName)}</h3>
                    <div class="meal-card-date">${formatDateTime(meal.createdAt)}</div>
                    <div class="meal-card-macros tabular">
                        <span class="micro-chip pro">P ${formatNum(meal.proteins)}g</span>
                        <span class="micro-chip car">G ${formatNum(meal.carbohydrates)}g</span>
                        <span class="micro-chip fat">L ${formatNum(meal.fats)}g</span>
                    </div>
                </div>
            </article>
        `).join("");

        el.historyGrid.querySelectorAll(".meal-gallery-card").forEach((card) => {
            const openHandler = () => {
                const meal = state.meals.find((m) => m.id === Number(card.dataset.mealId));
                if (meal) openMealModal(meal);
            };
            card.addEventListener("click", openHandler);
            card.addEventListener("keydown", (e) => {
                if (e.key === "Enter" || e.key === " ") {
                    e.preventDefault();
                    openHandler();
                }
            });
        });
    }

    function openMealModal(meal) {
        state.modalMealId = meal.id;
        renderModalContent(meal);
        el.modalBackdrop.classList.add("is-open");
        document.body.style.overflow = "hidden";
    }

    function renderModalContent(meal) {
        el.modalHeroImg.src = meal.imageUrl;
        el.modalHeroImg.alt = meal.dishName;
        el.modalBody.innerHTML = `
            ${buildMealDetailMarkup(meal, "modal")}
            <div class="modal-footer-actions">
                <button type="button" class="btn btn-soft js-pin-hero">Afficher dans le résumé principal</button>
                <button type="button" class="btn btn-ghost-danger js-delete-meal">Supprimer</button>
            </div>
        `;
        wireMealDetailInteractions(el.modalBody, meal, "modal");

        const pinBtn = el.modalBody.querySelector(".js-pin-hero");
        if (pinBtn) {
            pinBtn.addEventListener("click", () => {
                state.activeMealId = meal.id;
                renderActiveResult();
                closeMealModal();
                document.getElementById("analyser")?.scrollIntoView({ behavior: "smooth" });
            });
        }
        animateProgressBars(el.modalBody);
    }

    function closeMealModal() {
        state.modalMealId = null;
        el.modalBackdrop.classList.remove("is-open");
        document.body.style.overflow = "";
    }

    /* ======================================================================
       Utilities & Helpers
       ====================================================================== */

    function showToast(message, isError = false) {
        const toast = document.createElement("div");
        toast.className = `toast${isError ? " toast-error" : ""}`;
        toast.textContent = message;
        el.toastContainer.appendChild(toast);

        setTimeout(() => {
            toast.style.opacity = "0";
            toast.style.transform = "translateY(-8px)";
            toast.style.transition = "all 0.25s ease";
            setTimeout(() => toast.remove(), 260);
        }, 4200);
    }

    function updateActiveNavLink() {
        const sections = ["analyser", "statistiques", "historique"];
        let current = "analyser";
        const scrollPos = window.scrollY + 140;

        for (const id of sections) {
            const sec = document.getElementById(id);
            if (sec && sec.offsetTop <= scrollPos) {
                current = id;
            }
        }

        el.navLinks.forEach((link) => {
            link.classList.toggle("active", link.getAttribute("href") === `#${current}`);
        });
    }

    async function safeJson(res) {
        try {
            return await res.json();
        } catch {
            return null;
        }
    }

    function formatNum(value) {
        const n = Number(value || 0);
        return Number.isInteger(n) ? String(n) : n.toFixed(1).replace(".", ",");
    }

    function formatDateTime(isoString) {
        if (!isoString) return "";
        const date = new Date(isoString);
        return new Intl.DateTimeFormat("fr-FR", {
            day: "numeric",
            month: "short",
            year: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        }).format(date);
    }

    function formatShortDate(isoDate) {
        const [y, m, d] = isoDate.split("-").map(Number);
        const date = new Date(y, m - 1, d);
        return new Intl.DateTimeFormat("fr-FR", { day: "2-digit", month: "short" }).format(date);
    }

    function formatFullDate(isoDate) {
        const [y, m, d] = isoDate.split("-").map(Number);
        const date = new Date(y, m - 1, d);
        return new Intl.DateTimeFormat("fr-FR", {
            weekday: "short",
            day: "numeric",
            month: "long"
        }).format(date);
    }

    function getLocalDateIso(date) {
        const y = date.getFullYear();
        const m = String(date.getMonth() + 1).padStart(2, "0");
        const d = String(date.getDate()).padStart(2, "0");
        return `${y}-${m}-${d}`;
    }

    function escapeHtml(str) {
        if (str == null) return "";
        return String(str)
            .replaceAll("&", "&amp;")
            .replaceAll("<", "&lt;")
            .replaceAll(">", "&gt;")
            .replaceAll('"', "&quot;")
            .replaceAll("'", "&#39;");
    }
})();
