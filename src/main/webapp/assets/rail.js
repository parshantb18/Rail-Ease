"use strict";

document.querySelector("[data-print]")?.addEventListener("click", () => window.print());
document.querySelector("[data-back]")?.addEventListener("click", () => history.back());
document.querySelectorAll("form[data-confirm]").forEach(form => {
    form.addEventListener("submit", event => {
        if (!window.confirm(form.dataset.confirm)) event.preventDefault();
    });
});
document.querySelectorAll("[data-delete]").forEach(button => {
    button.addEventListener("click", event => {
        if (!window.confirm("Remove this record?")) event.preventDefault();
    });
});

const reservation = document.querySelector("#reservation");
if (reservation) {
    const passengers = document.querySelector("#passengers");
    const template = document.querySelector("#passenger-template");
    const selection = document.querySelector("#selection");
    const breakdown = document.querySelector("#fare-breakdown");
    const confirm = document.querySelector("#confirm");
    const filters = reservation.querySelector("[data-coach-filters]");
    const selected = new Map();
    const coaches = [...reservation.querySelectorAll(".coach-section")].map(section => ({
        section,
        name: section.querySelector("[data-seat]").dataset.coach,
        seats: [...section.querySelectorAll("[data-seat]")]
    }));
    const money = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });
    const fare = Number(reservation.dataset.fare);

    function showCoach(active) {
        for (const coach of coaches) {
            coach.section.hidden = coach !== active;
            coach.filter.setAttribute("aria-pressed", String(coach === active));
        }
    }

    function updateBooking() {
        let index = 0;
        for (const passenger of selected.values()) {
            index++;
            passenger.querySelectorAll("[data-key]").forEach(input => {
                input.name = input.dataset.key + index;
            });
        }
        reservation.elements.count.value = index;
        confirm.disabled = index === 0;
        reservation.dispatchEvent(new CustomEvent("selectionchange", {detail: [...selected.values()]}));
        selection.textContent = index ? index + " of 6 seats selected" : "Select a seat to add a passenger.";
        breakdown.textContent = index ? index + " × " + money.format(fare) : "";
        document.querySelector("#total").textContent = money.format(index * fare);
    }

    function removeSeat(button) {
        selected.get(button.dataset.seat).remove();
        selected.delete(button.dataset.seat);
        button.setAttribute("aria-pressed", "false");
        updateBooking();
    }

    for (const coach of coaches) {
        if (coaches.length > 1) {
            const filter = document.createElement("button");
            filter.type = "button";
            filter.textContent = coach.name + " · " + coach.seats.filter(seat => !seat.disabled).length + " available";
            filter.addEventListener("click", () => showCoach(coach));
            coach.filter = filter;
            filters.append(filter);
        }
        for (const button of coach.seats) {
            button.addEventListener("click", () => {
                const id = button.dataset.seat;
                if (selected.has(id)) {
                    removeSeat(button);
                    return;
                }
                if (selected.size === 6) {
                    selection.textContent = "Six seats selected. Remove a seat before choosing another.";
                    return;
                }
                const passenger = template.content.firstElementChild.cloneNode(true);
                const seatLabel = coach.name + " · Seat " + button.querySelector("strong").textContent;
                passenger.querySelector("legend").textContent = seatLabel;
                passenger.querySelector("[data-key=seat]").value = id;
                const remove = passenger.querySelector("[data-remove-seat]");
                remove.setAttribute("aria-label", "Remove " + seatLabel);
                remove.addEventListener("click", () => {
                    removeSeat(button);
                    if (coaches.length > 1) showCoach(coach);
                    if (reservation.dataset.currentStage === "seats") button.focus();
                });
                passengers.append(passenger);
                selected.set(id, passenger);
                button.setAttribute("aria-pressed", "true");
                updateBooking();
            });
        }
    }
    if (coaches.length > 1) {
        filters.hidden = false;
        showCoach(coaches.find(coach => coach.seats.some(seat => !seat.disabled)) ?? coaches[0]);
    }
}

const search = document.querySelector(".trip-search");
if (search) {
    const swap = search.querySelector("[data-swap]");
    const stationInputs = new Map();
    for (const select of [search.elements.source, search.elements.destination]) {
        const input = document.createElement("input");
        const suggestions = document.createElement("datalist");
        suggestions.id = "station-" + select.name;
        input.setAttribute("list", suggestions.id);
        input.autocomplete = "off";
        input.required = true;
        input.placeholder = "Enter a station name or code";
        const options = [...select.options].filter(option => option.value);
        for (const option of options) {
            const suggestion = document.createElement("option");
            suggestion.value = option.textContent.trim();
            suggestions.append(suggestion);
        }
        input.value = select.value ? select.selectedOptions[0].textContent.trim() : "";
        select.after(input, suggestions);
        select.hidden = true;
        select.required = false;
        input.addEventListener("input", () => {
            const value = input.value.trim().toLowerCase();
            const match = options.find(option => option.textContent.trim().toLowerCase() === value
                || option.textContent.split("·")[0].trim().toLowerCase() === value);
            select.value = match?.value ?? "";
            input.setCustomValidity(value && !match ? "Choose a station from the suggestions." : "");
        });
        stationInputs.set(select, input);
    }
    const source = search.elements.source;
    const destination = search.elements.destination;
    swap.hidden = false;
    swap.addEventListener("click", () => {
        [source.value, destination.value] = [destination.value, source.value];
        for (const [select, input] of stationInputs) {
            input.value = select.value ? select.selectedOptions[0].textContent.trim() : "";
            input.setCustomValidity("");
        }
    });
}

if (reservation) {
    const next = reservation.querySelector("[data-book-next]");
    const back = reservation.querySelector("[data-book-back]");
    const confirm = reservation.querySelector("#confirm");
    const chosen = reservation.querySelector("#chosen-seats");
    const panels = [...reservation.querySelectorAll("[data-stage]")];
    const steps = document.querySelectorAll("[data-book-step]");
    let stage = "seats";

    function setStage(name, focus = true) {
        stage = name;
        reservation.dataset.currentStage = name;
        panels.forEach(panel => { panel.hidden = panel.dataset.stage !== name; });
        for (const step of steps) {
            if (step.dataset.bookStep === name) step.setAttribute("aria-current", "step");
            else step.removeAttribute("aria-current");
        }
        back.hidden = name === "seats";
        next.hidden = name === "payment";
        next.textContent = name === "seats" ? "Continue to passenger details" : "Continue to payment";
        confirm.hidden = name !== "payment";
        if (focus) {
            const heading = name === "passengers" ? "#passenger-heading" : "#checkout-heading";
            reservation.querySelector(heading).focus();
        }
    }

    reservation.addEventListener("selectionchange", event => {
        const labels = event.detail.map(passenger => {
            const item = document.createElement("li");
            item.textContent = passenger.querySelector("legend").textContent;
            return item;
        });
        chosen.replaceChildren(...labels);
        next.disabled = labels.length === 0;
        if (!labels.length && stage !== "seats") setStage("seats");
    });
    next.addEventListener("click", () => {
        if (stage === "seats") {
            setStage("passengers");
        } else {
            const fields = [...reservation.querySelectorAll('[data-stage="passengers"] input, [data-stage="passengers"] select')];
            if (fields.every(field => field.reportValidity())) setStage("payment");
        }
    });
    back.addEventListener("click", () => setStage(stage === "payment" ? "passengers" : "seats"));
    reservation.addEventListener("submit", event => {
        if (stage !== "payment") event.preventDefault();
    });
    setStage("seats", false);
}

document.querySelectorAll("[data-password-toggle]").forEach(button => {
    const password = button.parentElement.querySelector("input");
    button.hidden = false;
    button.addEventListener("click", () => {
        const show = password.type === "password";
        password.type = show ? "text" : "password";
        button.setAttribute("aria-pressed", String(show));
        button.setAttribute("aria-label", show ? "Hide password" : "Show password");
    });
});

const trainControls = document.querySelector("[data-train-controls]");
if (trainControls) {
    const list = document.querySelector("[data-trains]");
    const cards = [...list.children];
    const sort = trainControls.querySelector("[data-train-sort]");
    const availableOnly = trainControls.querySelector("[data-train-available]");
    trainControls.hidden = false;
    trainControls.addEventListener("change", () => {
        cards.sort((a,b) => sort.value === "fare" ? Number(a.dataset.fare) - Number(b.dataset.fare)
            : sort.value === "available" ? Number(b.dataset.available) - Number(a.dataset.available)
            : a.dataset.departure.localeCompare(b.dataset.departure));
        for (const card of cards) {
            card.hidden = availableOnly.checked && Number(card.dataset.available) === 0;
            list.append(card);
        }
        document.querySelector("[data-no-filter-results]").hidden = cards.some(card => !card.hidden);
    });
}

const recordControls = document.querySelector("[data-filter-controls]");
if (recordControls) {
    const records = [...document.querySelectorAll("[data-record]")];
    const searchInput = recordControls.querySelector("[data-record-search]");
    const status = recordControls.querySelector("[data-record-status]");
    const count = recordControls.querySelector("[data-record-count]");
    function filterRecords() {
        const term = searchInput.value.trim().toLowerCase();
        let matches = 0;
        for (const record of records) {
            const text = (record.querySelector("summary") ?? record).textContent.toLowerCase();
            record.hidden = !text.includes(term) || Boolean(status?.value && record.dataset.status !== status.value);
            if (!record.hidden) matches++;
        }
        count.textContent = matches + (matches === 1 ? " result" : " results");
    }
    recordControls.hidden = false;
    searchInput.addEventListener("input",filterRecords);
    status?.addEventListener("change",filterRecords);
    filterRecords();
}

if (search) {
    const submit = search.querySelector('button[type="submit"], button:not([type])');
    const label = submit.innerHTML;
    search.addEventListener("submit", () => {
        submit.textContent = "Searching trains…";
        submit.disabled = true;
    });
    window.addEventListener("pageshow", () => {
        submit.innerHTML = label;
        submit.disabled = false;
    });
}
