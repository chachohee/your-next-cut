package com.yournextcut.visitor;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** @CurrentVisitor UUID 파라미터를 X-Visitor-Id 헤더로 채움 (Spring Security의 @AuthenticationPrincipal과 같은 방식) */
@Component
@RequiredArgsConstructor
public class CurrentVisitorArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String HEADER = "X-Visitor-Id";

    private final VisitorRepository visitorRepository;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentVisitor.class)
                && parameter.getParameterType().equals(UUID.class);
    }

    @Override
    public @Nullable Object resolveArgument(MethodParameter parameter, @Nullable ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, @Nullable WebDataBinderFactory binderFactory) {
        boolean required = parameter.getParameterAnnotation(CurrentVisitor.class).required();
        UUID visitorId = parseRegistered(webRequest.getHeader(HEADER));
        if (visitorId == null && required) {
            throw new BusinessException(ErrorCode.VISITOR_NOT_FOUND);
        }
        return visitorId;
    }

    /** 헤더가 없거나, UUID 형식이 아니거나, 등록되지 않았으면 null */
    private @Nullable UUID parseRegistered(@Nullable String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        UUID visitorId;
        try {
            visitorId = UUID.fromString(header.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
        return visitorRepository.existsById(visitorId) ? visitorId : null;
    }
}
