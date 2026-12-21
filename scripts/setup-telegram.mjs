import assert from "node:assert/strict";
const token = process.env.TELEGRAM_BOT_TOKEN?.trim() || "";
const url = process.env.PUBLIC_APP_URL?.trim().replace(/\/$/, "") || "";
const username = process.env.TELEGRAM_BOT_USERNAME?.trim().replace(/^@/, "") || "";
if (!/^[0-9]{5,20}:[A-Za-z0-9_-]{20,100}$/.test(token)) throw new Error("Set a valid TELEGRAM_BOT_TOKEN; its value is not logged.");
const origin = new URL(url);
assert.ok(origin.protocol === "https:" && origin.origin === url, "PUBLIC_APP_URL must be an HTTPS origin");
assert.match(username, /^[A-Za-z0-9_]{5,32}$/, "Set TELEGRAM_BOT_USERNAME");
const description = {
 ru: "Переезд без хаоса в документах. Relodoc подбирает маршрут, ведёт чек-лист, напоминает о сроках и помогает подготовить пакет самостоятельно. 5 направлений, апостиль и переводы, семейный профиль, локальная автопроверка PDF и экспорт PDF/ZIP. Экспертная проверка — по вашему запросу. Откройте приложение и начните с понятного следующего шага. Справочный помощник, не решение ведомства.",
 en: "A fresh start. An organised move. Relodoc builds your relocation checklist, tracks document dates and helps you prepare independently. Explore 5 routes, manage apostilles, translations and family documents, run local PDF pre-checks and export PDF/ZIP. Expert feedback is available on request. Open the app and take the next clear step. Informational guidance, not an official decision.",
};
const about = {
 ru: "Ваш переезд по шагам: документы, сроки и автопроверка. 5 маршрутов. RU/EN. Эксперт — по запросу.",
 en: "Relocation, step by step: documents, dates and pre-checks. 5 routes. RU/EN. Expert feedback on request.",
};
for (const s of Object.values(description)) assert.ok([...s].length <= 512);
for (const s of Object.values(about)) assert.ok([...s].length <= 120);
const commands = {
 ru: [{command:"start",description:"Открыть Relodoc"},{command:"help",description:"Помощь и приватность"},{command:"notify_on",description:"Включить личные уведомления"},{command:"notify_off",description:"Выключить уведомления"},{command:"cancel",description:"Отменить прикрепление файла"}],
 en: [{command:"start",description:"Open Relodoc"},{command:"help",description:"Help and privacy"},{command:"notify_on",description:"Enable personal notifications"},{command:"notify_off",description:"Disable notifications"},{command:"cancel",description:"Cancel file attachment"}],
};
if (!process.argv.includes("--apply")) {
 console.log("Configuration is valid. No remote changes made. Pass --apply to update this bot's descriptions, commands and menu button.");
 process.exit(0);
}
async function call(method, body) {
 try {
  const response = await fetch(`https://api.telegram.org/bot${token}/${method}`, {method:"POST",redirect:"error",headers:{"Content-Type":"application/json"},body:JSON.stringify(body),signal:AbortSignal.timeout(15000)});
  const data = await response.json();
  if (!response.ok || !data.ok) throw new Error();
 } catch {throw new Error(`Telegram setup failed at ${method}. Token and payload are not logged. Check settings, then rerun.`);}
}
for (const language_code of ["", "ru", "en"]) {
 const lang = language_code === "ru" ? "ru" : "en";
 await call("setMyDescription", {description:description[lang],language_code});
 await call("setMyShortDescription", {short_description:about[lang],language_code});
 await call("setMyCommands", {commands:commands[lang],language_code});
}
await call("setChatMenuButton", {menu_button:{type:"web_app",text:"Relodoc",web_app:{url:url+"/telegram"}}});
console.log("Descriptions, commands and menu button updated. Configure the Main Mini App and artwork in BotFather next.");
