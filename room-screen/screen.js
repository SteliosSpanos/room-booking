// A screen outside the application's origin: shows the state of one room, using the public API
const API = "http://localhost:8080/roombooking/api/rooms";
const REFRESH_MS = 30000;

const room = document.getElementById("room");
const state = document.getElementById("state");
const message = document.getElementById("message");
const list = document.getElementById("bookings");
const roomId = new URLSearchParams(location.search).get("roomId");

// Returns the JSON of a successful answer, otherwise throws with the message of the API
async function getJson(url) {
    const response = await fetch(url);
    const body = await response.json();
    if (!response.ok) {
        throw new Error(body.error);
    }
    return body;
}

function show(status, hours) {
    room.textContent = "Room " + status.code;
    state.textContent = status.until === null ? status.state : status.state + " until " + status.until;
    state.className = status.state.toLowerCase();
    message.textContent = hours.length === 0 ? "No bookings today." : "";
    list.replaceChildren();
    for (const h of hours) {
        const item = document.createElement("li");
        item.textContent = h.start + " - " + h.end;
        list.append(item);
    }
}

async function refresh() {
    try {
        const url = API + "/" + encodeURIComponent(roomId);
        const status = await getJson(url + "/status");
        // The date of the server, not of this screen
        const hours = await getJson(url + "/bookings?date=" + status.date);
        show(status, hours);
    } catch (error) {
        // Old information would be misleading, so we clear it
        state.textContent = "";
        state.className = "";
        list.replaceChildren();
        // fetch throws a TypeError when there is no answer at all
        message.textContent = error instanceof TypeError ? "Cannot reach the server. Retrying soon." : error.message;
    }
}

if (roomId === null) {
    message.textContent = "Add ?roomId=1 to the address.";
} else {
    refresh();
    setInterval(refresh, REFRESH_MS);
}
