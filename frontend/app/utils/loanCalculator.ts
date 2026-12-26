export type LoanInterestMethod = 'REDUCING_BALANCE' | 'FLAT_RATE'

export type LimitingFactor = 'SAFE_DTI_LIMIT' | 'EXPENSES_AND_BUFFER' | 'EXISTING_DEBT_LIMIT'

export type AffordabilityStatus = 'COMFORTABLE' | 'STRETCHED' | 'RISKY'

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

export interface BorrowingTier {
  monthlyPayment: number
  loanAmount: number
  totalPurchaseBudget: number
  totalInterest: number
  totalRepayment: number
  dtiPercent: number
  leftoverCashFlow: number
}

export interface TargetLoanAssessment {
  desiredLoanAmount: number
  monthlyPayment: number
  dtiPercent: number
  leftoverCashFlow: number
  overSafeLimitAmount: number
  status: AffordabilityStatus
}

export interface LoanAffordabilityResult {
  monthlyIncome: number
  existingMonthlyDebts: number
  monthlyExpenses: number
  safetyBufferPercent: number
  safetyBufferAmount: number
  netDisposableBeforeLoan: number
  currentDtiPercent: number
  annualInterestRate: number
  termMonths: number
  interestMethod: LoanInterestMethod
  downPayment: number
  limitingFactor: LimitingFactor
  bankMaxCausesDeficit: boolean
  stressTestApr: number
  stressTestSafeLoanAmount: number
  conservative: BorrowingTier
  recommended: BorrowingTier
  bankMax: BorrowingTier
  targetLoanAssessment: TargetLoanAssessment | null
}

function roundTo(val: number, digits: number): number {
  const factor = Math.pow(10, digits)
  return Math.round((val + Number.EPSILON) * factor) / factor
}

function floorTo(val: number, digits: number): number {
  const factor = Math.pow(10, digits)
  return Math.floor((val + 1e-12) * factor) / factor
}

export function maxPrincipalFromMonthlyPayment(
  monthlyPayment: number,
  annualInterestRate: number,
  termMonths: number,
  interestMethod: LoanInterestMethod,
  digits = 2,
): number {
  if (monthlyPayment <= 0 || termMonths <= 0) return 0
  if (interestMethod === 'FLAT_RATE') {
    const factor = 1 / termMonths + annualInterestRate / 1200
    return floorTo(monthlyPayment / factor, digits)
  }
  const r = annualInterestRate / 100 / 12
  if (r === 0) {
    return floorTo(monthlyPayment * termMonths, digits)
  }
  const factor = Math.pow(1 + r, termMonths)
  return floorTo((monthlyPayment * (factor - 1)) / (r * factor), digits)
}

export function monthlyPaymentForPrincipal(
  principal: number,
  annualInterestRate: number,
  termMonths: number,
  interestMethod: LoanInterestMethod,
  digits = 2,
): number {
  if (principal <= 0 || termMonths <= 0) return 0
  if (interestMethod === 'FLAT_RATE') {
    const flatTotalInterest = principal * (annualInterestRate / 100) * (termMonths / 12)
    const monthlyInterest = roundTo(flatTotalInterest / termMonths, digits)
    const basePrincipal = roundTo(principal / termMonths, digits)
    return roundTo(basePrincipal + monthlyInterest, digits)
  }
  const r = annualInterestRate / 100 / 12
  if (r === 0) {
    return roundTo(principal / termMonths, digits)
  }
  const factor = Math.pow(1 + r, termMonths)
  return roundTo((principal * r * factor) / (factor - 1), digits)
}

function buildTier(
  monthlyPaymentCap: number,
  income: number,
  existingDebts: number,
  netDisposableBeforeLoan: number,
  downPayment: number,
  apr: number,
  n: number,
  method: LoanInterestMethod,
  digits: number,
): BorrowingTier {
  const loanAmount = maxPrincipalFromMonthlyPayment(monthlyPaymentCap, apr, n, method, digits)
  const actualMonthlyPayment = loanAmount > 0 ? monthlyPaymentForPrincipal(loanAmount, apr, n, method, digits) : 0
  const totalRepayment = roundTo(actualMonthlyPayment * n, digits)
  const totalInterest = Math.max(0, roundTo(totalRepayment - loanAmount, digits))
  const totalPurchaseBudget = roundTo(loanAmount + downPayment, digits)
  const dtiPercent = income > 0 ? roundTo(((existingDebts + actualMonthlyPayment) / income) * 100, 1) : 0
  const leftoverCashFlow = roundTo(netDisposableBeforeLoan - actualMonthlyPayment, digits)

  return {
    monthlyPayment: actualMonthlyPayment,
    loanAmount,
    totalPurchaseBudget,
    totalInterest,
    totalRepayment,
    dtiPercent,
    leftoverCashFlow,
  }
}

export function assessLoanAffordability(params: {
  monthlyIncome: number
  existingMonthlyDebts: number
  monthlyExpenses: number
  annualInterestRate: number
  termMonths: number
  interestMethod: LoanInterestMethod
  safetyBufferPercent?: number
  downPayment?: number
  desiredLoanAmount?: number
  digits?: number
}): LoanAffordabilityResult {
  const digits = params.digits ?? 2
  const income = Math.max(0, Number(params.monthlyIncome) || 0)
  const existingDebts = Math.max(0, Number(params.existingMonthlyDebts) || 0)
  const expenses = Math.max(0, Number(params.monthlyExpenses) || 0)
  const apr = Math.max(0, Math.min(100, Number(params.annualInterestRate) || 0))
  const n = Math.max(1, Math.min(600, Math.round(Number(params.termMonths) || 1)))
  const bufferPct = Math.max(0, Math.min(50, Number(params.safetyBufferPercent ?? 15)))
  const downPayment = Math.max(0, Number(params.downPayment) || 0)
  const desiredLoan = Math.max(0, Number(params.desiredLoanAmount) || 0)

  const netDisposableBeforeLoan = roundTo(income - existingDebts - expenses, digits)
  const safetyBufferAmount = roundTo(income * (bufferPct / 100), digits)
  const currentDtiPercent = income > 0 ? roundTo((existingDebts / income) * 100, 1) : 0

  // Typical bank limit: 40% total DTI (usually ignores living expenses)
  const bankMaxPayment = income > 0 ? floorTo(Math.max(0, income * 0.4 - existingDebts), digits) : 0

  // Finora Safe Recommendation: <= 30% DTI AND preserves living expenses + safety buffer
  const safeDtiCap = income > 0 ? floorTo(Math.max(0, income * 0.3 - existingDebts), digits) : 0
  const safeCashFlowCap = income > 0 ? floorTo(Math.max(0, netDisposableBeforeLoan - safetyBufferAmount), digits) : 0
  const recommendedPayment = Math.min(safeDtiCap, safeCashFlowCap)

  // Conservative / stress-free tier: <= 20% DTI and extra +10% safety cushion
  const conservativeDtiCap = income > 0 ? floorTo(Math.max(0, income * 0.2 - existingDebts), digits) : 0
  const conservativeBufferPct = Math.min(50, bufferPct + 10)
  const conservativeBufferAmt = roundTo(income * (conservativeBufferPct / 100), digits)
  const conservativeCashFlowCap = income > 0 ? floorTo(Math.max(0, netDisposableBeforeLoan - conservativeBufferAmt), digits) : 0
  const conservativePayment = Math.min(recommendedPayment, conservativeDtiCap, conservativeCashFlowCap)

  let limitingFactor: LimitingFactor = 'SAFE_DTI_LIMIT'
  if (income > 0 && existingDebts >= income * 0.3) {
    limitingFactor = 'EXISTING_DEBT_LIMIT'
  } else if (safeCashFlowCap < safeDtiCap) {
    limitingFactor = 'EXPENSES_AND_BUFFER'
  }

  const conservative = buildTier(conservativePayment, income, existingDebts, netDisposableBeforeLoan, downPayment, apr, n, params.interestMethod, digits)
  const recommended = buildTier(recommendedPayment, income, existingDebts, netDisposableBeforeLoan, downPayment, apr, n, params.interestMethod, digits)
  const bankMax = buildTier(bankMaxPayment, income, existingDebts, netDisposableBeforeLoan, downPayment, apr, n, params.interestMethod, digits)

  const bankMaxCausesDeficit = netDisposableBeforeLoan - bankMaxPayment < 0

  const stressTestApr = roundTo(Math.min(100, apr + 2), 2)
  const stressTestSafeLoanAmount = maxPrincipalFromMonthlyPayment(
    recommendedPayment,
    stressTestApr,
    n,
    params.interestMethod,
    digits,
  )

  let targetLoanAssessment: TargetLoanAssessment | null = null
  if (desiredLoan > 0 && income > 0) {
    const desiredPayment = monthlyPaymentForPrincipal(desiredLoan, apr, n, params.interestMethod, digits)
    const desiredDti = roundTo(((existingDebts + desiredPayment) / income) * 100, 1)
    const desiredLeftover = roundTo(netDisposableBeforeLoan - desiredPayment, digits)
    const overSafe = Math.max(0, roundTo(desiredLoan - recommended.loanAmount, digits))

    let status: AffordabilityStatus
    if (desiredPayment <= recommendedPayment && desiredLeftover >= 0) {
      status = 'COMFORTABLE'
    } else if (desiredPayment <= bankMaxPayment && desiredLeftover >= 0) {
      status = 'STRETCHED'
    } else {
      status = 'RISKY'
    }

    targetLoanAssessment = {
      desiredLoanAmount: desiredLoan,
      monthlyPayment: desiredPayment,
      dtiPercent: desiredDti,
      leftoverCashFlow: desiredLeftover,
      overSafeLimitAmount: overSafe,
      status,
    }
  }

  return {
    monthlyIncome: income,
    existingMonthlyDebts: existingDebts,
    monthlyExpenses: expenses,
    safetyBufferPercent: bufferPct,
    safetyBufferAmount,
    netDisposableBeforeLoan,
    currentDtiPercent,
    annualInterestRate: apr,
    termMonths: n,
    interestMethod: params.interestMethod,
    downPayment,
    limitingFactor,
    bankMaxCausesDeficit,
    stressTestApr,
    stressTestSafeLoanAmount,
    conservative,
    recommended,
    bankMax,
    targetLoanAssessment,
  }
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
