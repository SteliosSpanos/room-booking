// Asks the REST API which rooms are free and shows them, without reloading the page
const form = document.getElementById("search-form");
const message = document.getElementById("message");
const table = document.getElementById("results");
const rows = table.querySelector("tbody");
let lastSearch = 0;

async function search(event) {
    event.preventDefault(); // stop the normal submit, which would reload the page

    const current = ++lastSearch;
    const url = form.dataset.api + "?" + new URLSearchParams(new FormData(form));
    let rooms = [];
    let text;
    try {
        const response = await fetch(url);
        const body = await response.json();
        if (response.ok) {
            rooms = body;
            text = rooms.length === 0 ? "No free rooms." : "Free rooms: " + rooms.length;
        } else {
            text = body.error; // the API explains what is wrong
        }
    } catch (error) {
        text = "Could not search for rooms.";
    }

    if (current !== lastSearch) {
        return; // a newer search was started, so this answer is old
    }

    message.textContent = text;
    rows.replaceChildren();
    for (const room of rooms) {
        const row = rows.insertRow();
        for (const value of [room.code, room.name, room.type, room.capacity]) {
            row.insertCell().textContent = value; // textContent never runs HTML
        }
    }
    table.hidden = rooms.length === 0;
}

form.addEventListener("submit", search);
