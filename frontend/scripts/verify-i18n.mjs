import fs from "node:fs";
import path from "node:path";
import assert from "node:assert/strict";
import ts from "typescript";
const root = path.resolve("src"),
  messages = JSON.parse(
    fs.readFileSync(path.join(root, "lib/i18n/messages.json"), "utf8"),
  );
const errors = [];
let calls = 0;
for (const [key, value] of Object.entries(messages)) {
  assert.ok(value.ru.trim() && value.en.trim(), `Empty translation: ${key}`);
  assert.ok(
    !/[А-Яа-яЁё]/.test(value.en),
    `Russian text in English dictionary: ${key}`,
  );
}
function scan(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const file = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      scan(file);
      continue;
    }
    if (!file.endsWith(".tsx") || file.includes("/lib/")) continue;
    const source = fs.readFileSync(file, "utf8"),
      tree = ts.createSourceFile(
        file,
        source,
        ts.ScriptTarget.Latest,
        true,
        ts.ScriptKind.TSX,
      );
    const fail = (node, message) => {
      const loc = tree.getLineAndCharacterOfPosition(node.getStart(tree));
      errors.push(`${path.relative(root, file)}:${loc.line + 1}: ${message}`);
    };
    function visit(node) {
      if (ts.isJsxText(node)) {
        const text = node.text.replace(/\s+/g, " ").trim();
        if (/[A-Za-zА-Яа-я]/.test(text) && !/^◈?\s*Relodoc(?: ·)?$/.test(text))
          fail(node, `Untranslated JSX text: ${text}`);
      }
      if (
        ts.isJsxAttribute(node) &&
        ["label", "title", "placeholder", "aria-label", "alt"].includes(
          node.name.getText(tree),
        ) &&
        node.initializer &&
        ts.isStringLiteral(node.initializer) &&
        /[A-Za-zА-Яа-я]/.test(node.initializer.text)
      )
        fail(node, "Static accessible text must use a translation");
      if (
        ts.isCallExpression(node) &&
        ts.isIdentifier(node.expression) &&
        node.expression.text === "t" &&
        node.arguments.length === 1 &&
        ts.isStringLiteral(node.arguments[0])
      ) {
        calls++;
        if (!messages[node.arguments[0].text])
          fail(node, `Missing dictionary key: ${node.arguments[0].text}`);
      }
      ts.forEachChild(node, visit);
    }
    visit(tree);
  }
}
scan(root);
assert.deepEqual(errors, [], errors.join("\n"));
console.log(
  `i18n checks passed: ${Object.keys(messages).length} bilingual entries, ${calls} static translation calls, no raw JSX UI text.`,
);
