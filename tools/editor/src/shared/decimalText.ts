const NUMBER_TEXT = /^[-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?$/;
const UNSIGNED_NUMBER_TEXT = /^\d*\.?\d+$/;
const WHOLE_NUMBER_TEXT = /^\d+$/;

export function isNumberText(text: unknown): boolean {
  return NUMBER_TEXT.test(String(text).trim());
}

export function isUnsignedNumberText(text: string): boolean {
  return UNSIGNED_NUMBER_TEXT.test(text);
}

export function isWholeNumberText(text: string): boolean {
  return WHOLE_NUMBER_TEXT.test(text);
}
