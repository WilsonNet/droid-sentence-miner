// Bundles the player into one self-contained page, which the app serves from its assets.
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { build } from "esbuild";

const source = new URL("./src/", import.meta.url);
const target = new URL("../app/src/main/assets/player/", import.meta.url);

const bundle = async (name) => {
  const result = await build({
    bundle: true,
    entryPoints: [new URL(name, source).pathname],
    format: "iife",
    legalComments: "inline",
    minify: true,
    target: "chrome120",
    write: false,
  });
  return result.outputFiles[0].text.trim();
};

const [page, style, script] = await Promise.all([
  readFile(new URL("index.html", source), "utf8"),
  bundle("style.css"),
  bundle("main.ts"),
]);
const html = page
  .replace("/*STYLE*/", () => style)
  .replace("/*SCRIPT*/", () => script.replaceAll("</script", "<\\/script"));
await mkdir(target, { recursive: true });
await writeFile(new URL("index.html", target), html);
