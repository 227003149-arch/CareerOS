import { Buffer } from 'node:buffer'
// Generate a complete one-page PDF large enough to exercise the multipart limit exception.
export function samplePdf() {
  const text = 'BT /F1 14 Tf 40 120 Td (Synthetic career profile) Tj ET'
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Count 1 /Kids [3 0 R] >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 600 800] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
    `<< /Length ${text.length} >>\nstream\n${text}\nendstream`,
    '<< /Length 240000 >>\nstream\n' + ' '.repeat(240000) + '\nendstream',
  ]
  let pdf = '%PDF-1.4\n'
  let table = 'xref\n0 7\n0000000000 65535 f \n'
  objects.forEach((object, index) => {
    table += String(pdf.length).padStart(10,'0') + ' 00000 n \n'
    pdf += `${index+1} 0 obj\n${object}\nendobj\n`
  })
  return Buffer.from(pdf + table + `trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n${pdf.length}\n%%EOF\n`)
}
