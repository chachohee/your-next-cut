package com.yournextcut.visitor;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터(UUID)에 X-Visitor-Id 헤더의 방문자 id를 넣어 줌.
 * 등록된 방문자인지까지 확인하고, 아니면 401 VISITOR_NOT_FOUND → 프론트가 재발급.
 *
 * <p>required = false면 헤더가 없거나 등록되지 않았을 때 null (예: 작품 상세의 "내가 본 엔딩 수")
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentVisitor {

    boolean required() default true;
}
