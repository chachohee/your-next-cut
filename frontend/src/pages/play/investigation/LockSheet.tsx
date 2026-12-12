import { useState, type FormEvent } from 'react'
import type { SceneLock } from '../../../api/types'
import { Sheet } from './Sheet'

type Props = {
  lock: SceneLock
  busy: boolean
  /** 서버에 맞는지 물어봄. 맞으면 true (다음 장면으로 넘어가는 것은 부모가 함) */
  onTry: (answer: string) => Promise<boolean>
  onClose: () => void
}

const KEYS = ['1', '2', '3', '4', '5', '6', '7', '8', '9']

/** 자물쇠 입력 (investigation.md 3장 4). 숫자형은 키패드, 글자형은 글자 입력. 횟수 제한 없음 */
export function LockSheet({ lock, busy, onTry, onClose }: Props) {
  const [answer, setAnswer] = useState('')
  const [result, setResult] = useState<'idle' | 'wrong' | 'opened'>('idle')
  // 틀릴 때마다 흔들림을 다시 시작하려고 key로 씀
  const [tries, setTries] = useState(0)
  const digits = lock.answerType === 'DIGITS'
  const full = [...answer].length >= lock.answerLength

  const submit = async (event?: FormEvent) => {
    event?.preventDefault()
    if (busy || !answer.trim() || result === 'opened') return
    const opened = await onTry(answer)
    if (opened) {
      setResult('opened')
      return
    }
    setResult('wrong')
    setTries((n) => n + 1)
    setAnswer('')
  }

  const press = (key: string) => {
    setResult('idle')
    setAnswer((value) => ([...value].length >= lock.answerLength ? value : value + key))
  }

  return (
    <Sheet label="LOCK" title={lock.prompt} onClose={onClose} className="lock-sheet">
      <form onSubmit={submit} className="lock-sheet__form">
        {digits ? (
          <>
            <div key={tries} className={`lock-slots ${result === 'wrong' ? 'is-wrong' : ''}`} aria-hidden="true">
              {Array.from({ length: lock.answerLength }, (_, i) => (
                <span key={i} className="lock-slots__slot">
                  {answer[i] ?? ''}
                </span>
              ))}
            </div>
            <p className="visually-hidden" aria-live="polite">
              {answer.length > 0 ? `입력 ${answer.split('').join(' ')}` : '입력 없음'}
            </p>
            <div className="lock-pad" role="group" aria-label="숫자 키패드">
              {KEYS.map((key) => (
                <button key={key} type="button" className="lock-pad__key" onClick={() => press(key)} disabled={busy}>
                  {key}
                </button>
              ))}
              <button
                type="button"
                className="lock-pad__key"
                onClick={() => setAnswer((value) => value.slice(0, -1))}
                disabled={busy || answer.length === 0}
                aria-label="한 글자 지우기"
              >
                ⌫
              </button>
              <button type="button" className="lock-pad__key" onClick={() => press('0')} disabled={busy}>
                0
              </button>
              <button type="submit" className="lock-pad__key is-submit" disabled={busy || !full}>
                확인
              </button>
            </div>
          </>
        ) : (
          <div key={tries} className={`lock-text ${result === 'wrong' ? 'is-wrong' : ''}`}>
            <label className="t-label-sm muted" htmlFor="lock-answer">
              {lock.answerLength}글자
            </label>
            <input
              id="lock-answer"
              className="lock-text__input"
              value={answer}
              onChange={(event) => {
                setResult('idle')
                setAnswer(event.target.value)
              }}
              maxLength={60}
              autoComplete="off"
              autoCapitalize="off"
              spellCheck={false}
              autoFocus
            />
            <button type="submit" className="choice-button lock-text__submit" disabled={busy || !answer.trim()}>
              <span className="t-body-strong">확인</span>
            </button>
          </div>
        )}
        <p className={`t-body lock-sheet__result ${result === 'opened' ? 'is-opened' : ''}`} role="status">
          {result === 'wrong' && '덜컥. 열리지 않는다.'}
          {result === 'opened' && '철컥. 열렸다.'}
          {result === 'idle' && busy && '확인하는 중…'}
        </p>
      </form>
    </Sheet>
  )
}
