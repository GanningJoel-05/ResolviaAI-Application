// =======================================================
// profile-pic-utils.js — ResolviaAI Profile Picture
// Include this on: profile.html, admin-profile.html,
//                  dashboard.js (via common), admin-dashboard.js
// =======================================================

// ── Storage Key Helpers ──────────────────────────────
function picKey(email)     { return "profilePic_"        + email; }
function privacyKey(email) { return "profilePicPrivacy_" + email; }

// ── Save profile picture (base64) ───────────────────
function saveProfilePic(email, base64) {
    try { localStorage.setItem(picKey(email), base64); return true; }
    catch(e) { console.error("Could not save profile pic:", e); return false; }
}

// ── Get profile picture ──────────────────────────────
function getProfilePic(email) {
    return localStorage.getItem(picKey(email)) || null;
}

// ── Save privacy setting ─────────────────────────────
// value: "public" | "private"
function savePrivacy(email, value) {
    localStorage.setItem(privacyKey(email), value);
}

// ── Get privacy setting ──────────────────────────────
function getPrivacy(email) {
    return localStorage.getItem(privacyKey(email)) || "public";
}

// ── Apply pic to any avatar element ─────────────────
// If pic exists: show <img>, hide initials text
// avatarEl = the circle div, initial = fallback letter
function applyPicToAvatar(avatarEl, email, initial) {
    if (!avatarEl) return;
    const pic = getProfilePic(email);
    if (pic) {
        avatarEl.innerHTML = `<img src="${pic}" alt="Profile"
            style="width:100%;height:100%;object-fit:cover;border-radius:50%;">`;
        avatarEl.style.padding = "0";
    } else {
        avatarEl.innerHTML = initial || "?";
        avatarEl.style.padding = "";
    }
}

// ── File → Compressed Base64 converter ──────────────────────────────────
// Resizes image to max 200x200px before storing as base64.
// A 2MB raw photo becomes ~15-50KB — eliminates localStorage quota risk
// when multiple users/admins each have profile photos stored.
function fileToBase64(file) {
    return new Promise((resolve, reject) => {
        if (file.size > 2 * 1024 * 1024) {
            reject(new Error("Image must be under 2MB"));
            return;
        }
        if (!file.type.startsWith("image/")) {
            reject(new Error("Please select an image file"));
            return;
        }
        const reader = new FileReader();
        reader.onerror = () => reject(new Error("Failed to read file"));
        reader.onload = (e) => {
            const img = new Image();
            img.onerror = () => reject(new Error("Failed to load image"));
            img.onload = () => {
                // Resize to max 200x200 maintaining aspect ratio
                const MAX = 200;
                let w = img.width, h = img.height;
                if (w > MAX || h > MAX) {
                    if (w > h) { h = Math.round(h * MAX / w); w = MAX; }
                    else       { w = Math.round(w * MAX / h); h = MAX; }
                }
                const canvas = document.createElement("canvas");
                canvas.width = w;
                canvas.height = h;
                canvas.getContext("2d").drawImage(img, 0, 0, w, h);
                // JPEG at 85% quality: excellent appearance, tiny file size
                resolve(canvas.toDataURL("image/jpeg", 0.85));
            };
            img.src = e.target.result;
        };
        reader.readAsDataURL(file);
    });
}