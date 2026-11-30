import { clsx, type ClassValue } from "clsx"
import { twMerge } from "tailwind-merge"

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}

/**
 * Formats integer cents into standard decimal currency representation.
 * e.g. 1999 -> "₹19.99" or "$19.99"
 */
export function formatCurrency(cents: number, symbol: string = "₹"): string {
  const isNegative = cents < 0
  const absVal = Math.abs(cents)
  const dollars = (absVal / 100).toLocaleString("en-IN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
  return `${isNegative ? "-" : ""}${symbol}${dollars}`
}
