// localStorage envuelto en try/catch (modo privado de Safari, cuota llena, etc.).

export function getItem(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

export function setItem(key: string, value: string) {
  try {
    localStorage.setItem(key, value)
  } catch {
    /* ignorar */
  }
}

export function removeItem(key: string) {
  try {
    localStorage.removeItem(key)
  } catch {
    /* ignorar */
  }
}
