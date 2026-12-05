import { useEffect, useEffectEvent, useState } from 'react'

export type Load<T> = { status: 'loading' } | { status: 'error'; error: unknown } | { status: 'done'; data: T }

/**
 * API 한 번 불러오기 + 다시 시도.
 * key(요청을 구분하는 값)가 바뀌면 새로 불러옴. 결과에 key를 같이 저장해서,
 * 요청이 바뀐 직후에는 렌더 중에 '불러오는 중'으로 판단 (effect 안에서 setState로 초기화하지 않음)
 */
export function useApi<T>(load: () => Promise<T>, key: string) {
  const [retry, setRetry] = useState(0)
  const fullKey = `${key}#${retry}`
  const [result, setResult] = useState<{ key: string; load: Load<T> } | null>(null)

  const run = useEffectEvent(() => load())

  useEffect(() => {
    let ignore = false
    run()
      .then((data) => !ignore && setResult({ key: fullKey, load: { status: 'done', data } }))
      .catch((error: unknown) => !ignore && setResult({ key: fullKey, load: { status: 'error', error } }))
    return () => {
      ignore = true
    }
  }, [fullKey])

  const state: Load<T> = result?.key === fullKey ? result.load : { status: 'loading' }
  return { state, reload: () => setRetry((n) => n + 1) }
}
