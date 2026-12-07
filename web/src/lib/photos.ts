import imageCompression from 'browser-image-compression'

/** Comprime antes de subir: máx. 1280 px, calidad ~0.7, ≤ 500 KB. */
export async function compressPhoto(file: File): Promise<File> {
  try {
    return await imageCompression(file, {
      maxWidthOrHeight: 1280,
      maxSizeMB: 0.5,
      initialQuality: 0.7,
      fileType: 'image/jpeg',
      useWebWorker: true,
    })
  } catch {
    return file // si falla la compresión, se intenta con la original (el backend valida ≤ 5 MB)
  }
}

/** Miniatura de Cloudinary (recorta y optimiza); otras URLs se devuelven igual. */
export function thumbUrl(url: string, size = 160): string {
  const marker = '/image/upload/'
  const i = url.indexOf(marker)
  if (i < 0) return url
  return `${url.slice(0, i + marker.length)}c_fill,w_${size},h_${size},q_auto,f_auto/${url.slice(i + marker.length)}`
}
