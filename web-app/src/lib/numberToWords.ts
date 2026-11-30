/**
 * Converts currency in paise to Indian words string format:
 * e.g., "INR Two Lakh Twenty Thousand Seven Hundred Nineteen Only"
 */
const units = [
  "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
  "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
  "Seventeen", "Eighteen", "Nineteen"
]

const tens = [
  "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
]

function convertRupees(n: number): string {
  if (n === 0) return ""
  if (n < 20) return units[n]
  if (n < 100) {
    const rem = n % 10
    return tens[Math.floor(n / 10)] + (rem > 0 ? ` ${units[rem]}` : "")
  }
  if (n < 1000) {
    const rem = n % 100
    return `${units[Math.floor(n / 100)]} Hundred` + (rem > 0 ? ` ${convertRupees(rem)}` : "")
  }
  if (n < 100000) {
    const rem = n % 1000
    return `${convertRupees(Math.floor(n / 1000))} Thousand` + (rem > 0 ? ` ${convertRupees(rem)}` : "")
  }
  if (n < 10000000) {
    const rem = n % 100000
    return `${convertRupees(Math.floor(n / 100000))} Lakh` + (rem > 0 ? ` ${convertRupees(rem)}` : "")
  }
  const rem = n % 10000000
  return `${convertRupees(Math.floor(n / 10000000))} Crore` + (rem > 0 ? ` ${convertRupees(rem)}` : "")
}

export function convertPaiseToIndianWords(paise: number | string): string {
  const numPaise = Math.round(Number(paise) || 0)
  const rupees = Math.floor(numPaise / 100)
  const remainingPaise = numPaise % 100

  let text = "INR "
  if (rupees === 0 && remainingPaise === 0) {
    text += "Zero"
  } else if (rupees > 0) {
    text += convertRupees(rupees)
  }
  if (remainingPaise > 0) {
    if (rupees > 0) text += " and "
    text += `${convertRupees(remainingPaise)} Paise`
  }
  text += " Only"
  return text
}
