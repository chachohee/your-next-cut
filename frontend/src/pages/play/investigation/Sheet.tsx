import { useEffect, useRef, type ReactNode } from 'react'

type Props = {
  title: string
  /** 제목 위 작은 라벨 (CLUE, LOCK …) */
  label: string
  onClose: () => void
  children: ReactNode
  className?: string
}

/**
 * 조사 모드의 아래 시트 (확대 카드·수첩·힌트·자물쇠). 내 기록 지우기 시트와 같은 방식:
 * <dialog>.showModal()이라 뒤 화면은 눌리지 않고, 포커스가 시트 안에서만 돌고, Esc로 닫힘
 */
export function Sheet({ title, label, onClose, children, className = '' }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) dialog.showModal()
  }, [])

  return (
    <dialog
      ref={dialogRef}
      className={`case-sheet ${className}`}
      aria-labelledby="case-sheet-title"
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      onClick={(event) => {
        // 시트 바깥(어두운 배경)을 누르면 닫힘
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <div className="case-sheet__body">
        <p className="t-label case-sheet__label">{label}</p>
        <h2 id="case-sheet-title" className="t-display-md">
          {title}
        </h2>
        {children}
        <button type="button" className="case-sheet__close chip" onClick={onClose}>
          닫기
        </button>
      </div>
    </dialog>
  )
}
