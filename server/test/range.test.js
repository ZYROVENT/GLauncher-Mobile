import assert from "node:assert/strict";
import test from "node:test";
import { parseRangeHeader } from "../src/range.js";

const TOTAL = 1000;

test("sin cabecera devuelve null (archivo completo)", () => {
  assert.equal(parseRangeHeader(undefined, TOTAL), null);
  assert.equal(parseRangeHeader("", TOTAL), null);
});

test("rango cerrado normal", () => {
  assert.deepEqual(parseRangeHeader("bytes=0-499", TOTAL), { start: 0, end: 499 });
});

test("rango abierto se cierra en el último byte", () => {
  assert.deepEqual(parseRangeHeader("bytes=500-", TOTAL), { start: 500, end: 999 });
});

test("rango que se pasa del final se recorta", () => {
  assert.deepEqual(parseRangeHeader("bytes=900-99999", TOTAL), { start: 900, end: 999 });
});

test("sufijo pide los últimos bytes", () => {
  assert.deepEqual(parseRangeHeader("bytes=-100", TOTAL), { start: 900, end: 999 });
});

test("rango fuera del archivo es inválido", () => {
  assert.deepEqual(parseRangeHeader("bytes=1000-1200", TOTAL), { invalid: true });
  assert.deepEqual(parseRangeHeader("bytes=0-", 0), { invalid: true });
  assert.deepEqual(parseRangeHeader("bytes=-0", TOTAL), { invalid: true });
});

test("cabeceras que no son de bytes se ignoran", () => {
  assert.equal(parseRangeHeader("items=0-5", TOTAL), null);
  assert.equal(parseRangeHeader("bytes=abc", TOTAL), null);
});
