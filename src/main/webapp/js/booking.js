// Shows the booked hours of the chosen room and date, without reloading the page
const form = document.getElementById("booking-form");
const booked = document.getElementById("booked");
const strip = document.getElementById("strip");

// Minutes after midnight as "HH:mm", the format of the API
function toTime(minutes) {
    const hh = String(Math.floor(minutes / 60)).padStart(2, "0");
    const mm = String(minutes % 60).padStart(2, "0");
    return hh + ":" + mm;
}

// One cell for each quarter of an hour from 8 to 21; the booked ones are coloured
function drawStrip(hours) {
    for (let minutes = 8 * 60; minutes < 21 * 60; minutes += 15) {
        const cell = document.createElement("span");
        const from = toTime(minutes);
        const to = toTime(minutes + 15);
        // "HH:mm" strings compare in time order
        const taken = hours.some(h => h.start < to && from < h.end);
        cell.textContent = minutes % 60 === 0 ? minutes / 60 : ""; // label only the full hours
        cell.title = from + " - " + to + " " + (taken ? "booked" : "free");
        cell.className = taken ? "booked" : "";
        strip.append(cell);
    }
}

async function showBookedHours() {
    const roomId = form.elements.roomId.value;
    const date = form.elements.date.value;
    booked.textContent = "";
    strip.replaceChildren();
    if (roomId === "" || date === "") {
        return;
    }

    const url = form.dataset.api + "/" + roomId + "/bookings?date=" + date;
    let message;
    let hours = null; // stays null if the request fails
    try {
        const response = await fetch(url);
        if (!response.ok) {
            throw new Error("HTTP " + response.status);
        }
        hours = await response.json();
        const list = hours.map(h => h.start + " - " + h.end).join(", ");
        message = hours.length === 0 ? "No bookings on this day." : "Already booked: " + list;
    } catch (error) {
        message = "Could not load the booked hours.";
    }

    // The user may have changed the choice while we were waiting
    if (roomId === form.elements.roomId.value && date === form.elements.date.value) {
        booked.textContent = message;
        strip.replaceChildren(); // an earlier answer may have drawn it already
        if (hours !== null) {
            drawStrip(hours);
        }
    }
}

form.elements.roomId.addEventListener("change", showBookedHours);
form.elements.date.addEventListener("change", showBookedHours);
showBookedHours(); // after a failed POST the two fields are already filled
