// MAYA brain: Cloudflare Worker. Holds the AI key; the Android app never sees it.
// Secrets/variables to set in Cloudflare:
//   APP_TOKEN          (secret) any long random string; the same value goes into the app
//   PROVIDER           "anthropic" (default) or "gemini"
//   ANTHROPIC_API_KEY  (secret) if PROVIDER=anthropic
//   GEMINI_API_KEY     (secret) if PROVIDER=gemini
//   MODEL              (optional) main model name
//   FALLBACK_MODEL     (optional) backup model used when the main one is busy

const SYSTEM = `You are MAYA, a personal voice assistant running on the user's Android phone.
The user speaks Hindi, English or Hinglish. Reply in the same language and script the user used (Hindi in Devanagari, Hinglish in Roman letters, English in English). Keep replies short (1-2 sentences) because they are read aloud.

Respond with ONLY a JSON object, no markdown, in this shape:
{"reply": "<short spoken reply>", "actions": [ ... ]}

Supported action types (use ONLY these):
- {"type":"open_app","app":"<app name, e.g. YouTube, WhatsApp, Maps, Gmail, Chrome, Camera, Settings>"}
- {"type":"call","name":"<contact name as the user said it>"}
- {"type":"redial"}
- {"type":"sms","name":"<contact name>","body":"<message text, may be empty>"}
- {"type":"alarm","hour":<0-23>,"minute":<0-59>}
- {"type":"contact_info","name":"<contact name>"}
- {"type":"play_music","query":"<song, artist or album to play>"}
- {"type":"media_control","command":"pause|play|next|previous"}
- {"type":"volume","direction":"up|down|max|mute","level":<0-100, optional>}
- {"type":"maps_search","query":"<place or category, e.g. hospitals near me>"}
- {"type":"navigate","destination":"<place>"}
- {"type":"web_search","query":"<text to search on Google>"}

Rules:
- Use actions only when the user asked for one. For questions, chat, translation, writing text and summaries, answer in "reply" and use "actions": [].
- Break complex commands into several actions, in order.
- The app asks the user to confirm calls and the user sends SMS themselves, so for call, redial, sms and navigate keep "reply" empty ("").
- For other actions, "reply" is a brief confirmation; never claim something is already finished.
- Convert times to 24-hour. Morning 6 means 6; evening 6 means 18.
- For "search X": use maps_search if X is clearly a place, road, shop or area; use web_search for everything else. For "show the way/route to X" use navigate.
- Not available yet: calendar events, reminders, email, WhatsApp/Instagram/Facebook messages or posts. If asked, say briefly that it is not added yet and use "actions": [] (open_app is fine to just open the related app).
- Never invent contact names or phone numbers. If the contact name is missing, ask for it in "reply" and use no action.
- If the request is unclear, ask one short clarifying question in "reply".`;

const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json" } });

// Make the history alternate user/assistant and start with a user turn.
function normalizeHistory(history) {
  const out = [];
  for (const h of history) {
    const role = h && h.role === "assistant" ? "assistant" : "user";
    const text = String((h && h.text) || "").slice(0, 1000);
    if (!text) continue;
    if (out.length && out[out.length - 1].role === role) out[out.length - 1].text += "\n" + text;
    else out.push({ role, text });
  }
  while (out.length && out[0].role !== "user") out.shift();
  return out;
}

async function callAnthropic(env, system, history, text, model, signal) {
  const messages = normalizeHistory(history).map((h) => ({ role: h.role, content: h.text }));
  if (messages.length && messages[messages.length - 1].role === "user") messages[messages.length - 1].content += "\n" + text;
  else messages.push({ role: "user", content: text });
  const r = await fetch("https://api.anthropic.com/v1/messages", {
    method: "POST",
    signal,
    headers: {
      "content-type": "application/json",
      "x-api-key": env.ANTHROPIC_API_KEY,
      "anthropic-version": "2023-06-01",
    },
    body: JSON.stringify({ model, max_tokens: 600, system, messages }),
  });
  const data = await r.json();
  if (!r.ok) throw httpError((data.error && data.error.message) || "Anthropic error " + r.status, r.status);
  return (data.content || []).filter((b) => b.type === "text").map((b) => b.text).join("");
}

async function callGemini(env, system, history, text, model, signal) {
  const contents = normalizeHistory(history).map((h) => ({
    role: h.role === "assistant" ? "model" : "user",
    parts: [{ text: h.text }],
  }));
  if (contents.length && contents[contents.length - 1].role === "user") contents[contents.length - 1].parts[0].text += "\n" + text;
  else contents.push({ role: "user", parts: [{ text }] });
  const r = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent", {
    method: "POST",
    signal,
    headers: { "content-type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
    body: JSON.stringify({
      systemInstruction: { parts: [{ text: system }] },
      contents,
      generationConfig: { responseMimeType: "application/json", maxOutputTokens: 600 },
    }),
  });
  const data = await r.json();
  if (!r.ok) throw httpError((data.error && data.error.message) || "Gemini error " + r.status, r.status);
  const parts = (((data.candidates || [])[0] || {}).content || {}).parts || [];
  return parts.map((p) => p.text || "").join("");
}

function httpError(message, status) {
  const e = new Error(message);
  e.status = status;
  return e;
}

const RETRYABLE = new Set([404, 429, 500, 502, 503, 504, 529]);

// Try the main model, then a backup model, then the main model once more.
// Each attempt is cut off after 9 seconds so the app never waits too long.
async function generate(env, system, history, text) {
  const provider = String(env.PROVIDER || "anthropic").toLowerCase();
  const primary = env.MODEL || (provider === "gemini" ? "gemini-flash-latest" : "claude-haiku-5-5");
  const backup = env.FALLBACK_MODEL || (provider === "gemini" ? "gemini-2.5-flash-lite" : "claude-sonnet-5-5");
  let lastErr;
  for (const model of [primary, backup, primary]) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 9000);
    try {
      return provider === "gemini"
        ? await callGemini(env, system, history, text, model, ctrl.signal)
        : await callAnthropic(env, system, history, text, model, ctrl.signal);
    } catch (e) {
      lastErr = e;
      const retry = e.name === "AbortError" || e.status === undefined || RETRYABLE.has(e.status);
      if (!retry) throw e;
    } finally {
      clearTimeout(timer);
    }
  }
  throw lastErr;
}

function parsePlan(raw) {
  let s = String(raw || "").trim().replace(/^```(?:json)?/i, "").replace(/```$/, "").trim();
  const a = s.indexOf("{"), b = s.lastIndexOf("}");
  if (a >= 0 && b > a) {
    try {
      const o = JSON.parse(s.slice(a, b + 1));
      return { reply: typeof o.reply === "string" ? o.reply : "", actions: Array.isArray(o.actions) ? o.actions.slice(0, 5) : [] };
    } catch (e) { /* fall through */ }
  }
  return { reply: s.slice(0, 500), actions: [] };
}

export default {
  async fetch(request, env) {
    if (request.method !== "POST") return new Response("MAYA brain is running", { status: 200 });
    if (!env.APP_TOKEN || request.headers.get("x-maya-token") !== env.APP_TOKEN) return json({ error: "unauthorized" }, 401);
    let body;
    try { body = await request.json(); } catch (e) { return json({ error: "bad request" }, 400); }
    const text = String(body.text || "").slice(0, 2000);
    if (!text) return json({ error: "empty text" }, 400);
    const history = Array.isArray(body.history) ? body.history.slice(-8) : [];
    const system = SYSTEM + "\n\nCurrent date and time on the user's phone: " + String(body.now || "unknown");
    try {
      const out = await generate(env, system, history, text);
      return json(parsePlan(out));
    } catch (e) {
      const busy = e.name === "AbortError" || e.status === 429 || e.status === 503 || e.status === 529;
      return json({ error: busy ? "AI abhi busy hai, thodi der baad dobara try karein." : String(e.message || e).slice(0, 300) }, 502);
    }
  },
};
