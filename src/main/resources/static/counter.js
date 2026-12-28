const form = document.querySelector("#checkout");
const statusText = document.querySelector("#status");
const storageKey = "kadapa-counter-draft-v1";
const rupees = new Intl.NumberFormat("en-IN", {style: "currency", currency: "INR", minimumFractionDigits: 0});

// Create the UUID that CheckoutService expects for each new sale.
// The fallback also works when the phone opens the laptop's local HTTP address.
function newSaleToken() {
    if (typeof crypto.randomUUID === "function") {
        return crypto.randomUUID();
    }

    const bytes = crypto.getRandomValues(new Uint8Array(16));
    bytes[6] = (bytes[6] & 0x0f) | 0x40;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;

    const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");

    return [
        hex.slice(0, 8),
        hex.slice(8, 12),
        hex.slice(12, 16),
        hex.slice(16, 20),
        hex.slice(20)
    ].join("-");
}

function emptyDraft() {
    return {
        token: newSaleToken(),
        payment: "",
        lines: [],
        pending: false
    };
}
let draft = JSON.parse(sessionStorage.getItem(storageKey)) || emptyDraft();
let busy = false;

function quantityButton(label, description, action) {
    const button = document.createElement("button");
    button.textContent = label;
    button.setAttribute("aria-label", description);
    button.disabled = draft.pending;
    button.onclick = action;
    return button;
}

function changeQuantity(line, quantity) {
    if (quantity > 999) return;
    line.quantity = quantity;
    draft.lines = draft.lines.filter(item => item.quantity > 0);
    render();
}

const cartDialog = document.querySelector("#cart-dialog");
const cartBar = document.querySelector("#cart-bar");
const cartSummary = document.querySelector("#cart-summary");
const openCart = document.querySelector("#open-cart");
const counterNotice = document.querySelector("#counter-notice");
const cartNotice = document.querySelector("#cart-notice");

openCart.addEventListener("click", () => {
    cartNotice.append(statusText);
    cartDialog.showModal();
});

cartDialog.addEventListener("close", () => {
    counterNotice.append(statusText);
});

document.querySelector("#close-cart").addEventListener("click", () => {
    cartDialog.close();
});

function render() {
    sessionStorage.setItem(storageKey, JSON.stringify(draft));
    const cart = document.querySelector("#cart");
    cart.replaceChildren();
    if (!draft.lines.length) cart.textContent = "Tap a menu item to start.";
    let paise = 0;
    for (const line of draft.lines) {
        const subtotal = Math.round(Number(line.price) * 100) * line.quantity;
        paise += subtotal;
        const row = document.createElement("div");
        row.className = "cart-row";
        const name = document.createElement("strong");
        name.textContent = line.name + " · " + rupees.format(subtotal / 100);
        const controls = document.createElement("div");
        controls.className = "quantity";
        controls.append(quantityButton("−", "Reduce " + line.name, () => changeQuantity(line, line.quantity - 1)),
            String(line.quantity),
            quantityButton("+", "Add " + line.name, () => changeQuantity(line, line.quantity + 1)),
            quantityButton("Remove", "Remove " + line.name, () => changeQuantity(line, 0)));
        row.append(name, controls);
        cart.append(row);
    }
    document.querySelector("#total").textContent = rupees.format(paise / 100);

    const itemCount = draft.lines.reduce((sum, line) => sum + line.quantity, 0);

    cartBar.hidden = itemCount === 0;
    cartSummary.textContent =
        `${itemCount} ${itemCount === 1 ? "item" : "items"} · ${rupees.format(paise / 100)}`;

    if (itemCount === 0 && cartDialog.open) {
        cartDialog.close();
    }
    for (const radio of form.elements.payment) {
        radio.checked = draft.payment === radio.value;
        radio.disabled = draft.pending;
    }
    document.querySelectorAll("button.counter-add").forEach(button => {
        button.disabled = busy || draft.pending;
    });
    const submit = document.querySelector("#record");
    submit.disabled = busy || !draft.lines.length || !draft.payment;
    submit.textContent = busy ? "Saving…" : draft.pending ? "Retry same sale" : "Record sale";
}

for (const button of document.querySelectorAll("button.counter-add")) {
    button.onclick = () => {
        if (busy || draft.pending) return;

        const id = Number(button.dataset.id);
        let line = draft.lines.find(item => item.id === id);

        if (!line) {
            line = {
                id,
                name: button.dataset.name,
                price: button.dataset.price,
                quantity: 0
            };
            draft.lines.push(line);
        }

        changeQuantity(line, line.quantity + 1);
    };
}
form.onchange = event => {
    if (event.target.name === "payment") {
        draft.payment = event.target.value;
        render();
    }
};
form.onsubmit = async event => {
    event.preventDefault();
    if (busy || !draft.payment || !draft.lines.length) return;
    busy = true;
    draft.pending = true;
    render();
    try {
        const result = await fetch(form.action, {
            method: "POST",
            headers: {"Content-Type": "application/json", "X-CSRF-TOKEN": form.elements._csrf.value},
            body: JSON.stringify({token: draft.token, payment: draft.payment,
                lines: draft.lines.map(({id, price, quantity}) => ({id, price, quantity}))})
        });
        if (result.redirected || result.status === 403) {
            location.assign("/login");
            return;
        }
        const data = await result.json();
        if (result.status === 400 && data.message) {
            draft.pending = false;
            statusText.textContent = data.message;
        } else if (result.ok && data.id) {
            statusText.textContent =
                `Order ${data.dailyOrderNumber} saved · ${rupees.format(data.total)} · ${data.payment}`;
            draft = emptyDraft();
        } else throw new Error("Unconfirmed");
    } catch {
        statusText.textContent = "Save unconfirmed. Retry this sale to check its receipt.";
    } finally {
        busy = false;
        render();
    }
};
render();
