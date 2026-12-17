import { useState } from 'react'
import './PopNumber.css'

type Props = {
  value: number
  /** 화면에 보일 글자 (예: 1,200P). 기본은 천 단위 쉼표 */
  format?: (value: number) => string
  /** 처음 나타날 때도 자릿수마다 튀어 오름 (선택 결과 비율처럼 새로 보이는 숫자) */
  animateOnMount?: boolean
  className?: string
}

/**
 * 숫자가 바뀌면 바뀐 자릿수만 아래에서 튀어 오름 (자릿수마다 40ms씩 차례로).
 * 오른쪽 끝에서 몇 번째 글자인지로 key를 잡아서, 같은 자리의 글자가 바뀔 때만 새로 그려짐.
 * 화면 읽기 프로그램에는 숨긴 글자로 전체 값을 한 번만 읽힘 (움직이는 글자들은 aria-hidden)
 */
export function PopNumber({ value, format = (v) => v.toLocaleString(), animateOnMount = false, className }: Props) {
  const text = format(value)
  // 직전 글자를 기억해서 같은 자리(오른쪽에서 몇 번째)의 글자가 바뀐 것만 움직임. 렌더 중에 바로 갱신(React 권장 방식)
  const [seen, setSeen] = useState({ text, prev: animateOnMount ? '' : text })
  if (seen.text !== text) setSeen({ text, prev: seen.text })

  const chars = [...text]
  const prev = [...seen.prev]
  let order = 0
  return (
    <>
      <span className="visually-hidden">{text}</span>
      <span className={className ? `pop-number ${className}` : 'pop-number'} aria-hidden="true">
        {chars.map((ch, i) => {
          const fromRight = chars.length - i
          const changed = /\d/.test(ch) && prev[prev.length - fromRight] !== ch
          return (
            <span
              key={`${fromRight}-${ch}`}
              className={changed ? 'pop-number__char is-pop' : 'pop-number__char'}
              style={changed ? { animationDelay: `${50 + 40 * order++}ms` } : undefined}
            >
              {ch}
            </span>
          )
        })}
      </span>
    </>
  )
}
