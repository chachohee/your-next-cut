export const dateTime = (value: string) =>
  new Date(value).toLocaleString('ko-KR', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })

export const dateOnly = (value: string) =>
  new Date(value).toLocaleDateString('ko-KR', { year: 'numeric', month: 'long', day: 'numeric' })

export const points = (amount: number) => `${amount.toLocaleString('ko-KR')}P`

export const signedPoints = (amount: number) => `${amount > 0 ? '+' : ''}${points(amount)}`
