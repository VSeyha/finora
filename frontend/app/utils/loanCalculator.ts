export type LoanInterestMethod = 'REDUCING_BALANCE' | 'FLAT_RATE'

export interface AmortizationRow {
  month: number
  payment: number
  principal: number
  interest: number
  extraPayment: number
  remainingBalance: number
}

export interface LoanResult {
  assetPrice: number
  downPayment: number
  downPaymentPercent: number
  loanPrincipal: number
  monthlyPayment: number
  totalInterest: number
  totalRepayment: number
  totalCost: number
  termMonths: number
  actualMonths: number
  monthsSaved: number
  schedule: AmortizationRow[]
}

function roundTo(val: number, digits: number): number {
  const factor = Math.pow(10, digits)
  return Math.round((val + Number.EPSILON) * factor) / factor
}

export function calculateLoan(params: {
  assetPrice: number
  downPayment: number
  annualInterestRate: number
  termMonths: number
  interestMethod: LoanInterestMethod
  extraMonthlyPayment: number
  digits?: number
}): LoanResult {
  const digits = params.digits ?? 2
  const assetPrice = Math.max(0, Number(params.assetPrice) || 0)
  const downPayment = Math.min(assetPrice, Math.max(0, Number(params.downPayment) || 0))
  const apr = Math.max(0, Number(params.annualInterestRate) || 0)
  const n = Math.max(1, Math.min(600, Math.round(Number(params.termMonths) || 1)))
  const extra = Math.max(0, Number(params.extraMonthlyPayment) || 0)
  const principal = roundTo(assetPrice - downPayment, digits)
  const downPaymentPercent = assetPrice > 0 ? roundTo((downPayment / assetPrice) * 100, 1) : 0

  if (principal <= 0) {
    return {
      assetPrice,
      downPayment,
      downPaymentPercent,
      loanPrincipal: 0,
      monthlyPayment: 0,
      totalInterest: 0,
      totalRepayment: 0,
      totalCost: downPayment,
      termMonths: n,
      actualMonths: 0,
      monthsSaved: n,
      schedule: [],
    }
  }

  const schedule: AmortizationRow[] = []
  let balance = principal
  let totalInterest = 0
  let totalRepayment = 0
  let monthlyPayment = 0

  if (params.interestMethod === 'FLAT_RATE') {
    const flatTotalInterest = principal * (apr / 100) * (n / 12)
    const monthlyInterest = roundTo(flatTotalInterest / n, digits)
    const basePrincipal = roundTo(principal / n, digits)
    monthlyPayment = roundTo(basePrincipal + monthlyInterest, digits)

    for (let m = 1; m <= n && balance > 0; m++) {
      const interestPart = monthlyInterest
      const principalPart = m === n || basePrincipal >= balance ? balance : basePrincipal
      const extraPart = Math.min(extra, Math.max(0, roundTo(balance - principalPart, digits)))
      const totalPrincipalPaid = roundTo(principalPart + extraPart, digits)
      balance = Math.max(0, roundTo(balance - totalPrincipalPaid, digits))
      const paymentThisMonth = roundTo(totalPrincipalPaid + interestPart, digits)

      totalInterest = roundTo(totalInterest + interestPart, digits)
      totalRepayment = roundTo(totalRepayment + paymentThisMonth, digits)

      schedule.push({
        month: m,
        payment: paymentThisMonth,
        principal: principalPart,
        interest: interestPart,
        extraPayment: extraPart,
        remainingBalance: balance,
      })
    }
  } else {
    const r = apr / 100 / 12
    if (r === 0) {
      monthlyPayment = roundTo(principal / n, digits)
    } else {
      const factor = Math.pow(1 + r, n)
      monthlyPayment = roundTo((principal * r * factor) / (factor - 1), digits)
    }

    for (let m = 1; m <= n && balance > 0; m++) {
      const interestPart = roundTo(balance * r, digits)
      let scheduledPrincipal = roundTo(monthlyPayment - interestPart, digits)
      if (scheduledPrincipal < 0) scheduledPrincipal = 0

      let principalPart = 0
      let extraPart = 0
      if (m === n || scheduledPrincipal >= balance) {
        principalPart = balance
        extraPart = 0
      } else {
        principalPart = scheduledPrincipal
        extraPart = Math.min(extra, Math.max(0, roundTo(balance - principalPart, digits)))
      }

      const totalPrincipalPaid = roundTo(principalPart + extraPart, digits)
      balance = Math.max(0, roundTo(balance - totalPrincipalPaid, digits))
      const paymentThisMonth = roundTo(totalPrincipalPaid + interestPart, digits)

      totalInterest = roundTo(totalInterest + interestPart, digits)
      totalRepayment = roundTo(totalRepayment + paymentThisMonth, digits)

      schedule.push({
        month: m,
        payment: paymentThisMonth,
        principal: principalPart,
        interest: interestPart,
        extraPayment: extraPart,
        remainingBalance: balance,
      })
    }
  }

  return {
    assetPrice,
    downPayment,
    downPaymentPercent,
    loanPrincipal: principal,
    monthlyPayment,
    totalInterest,
    totalRepayment,
    totalCost: roundTo(downPayment + totalRepayment, digits),
    termMonths: n,
    actualMonths: schedule.length,
    monthsSaved: Math.max(0, n - schedule.length),
    schedule,
  }
}
