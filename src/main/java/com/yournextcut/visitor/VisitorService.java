package com.yournextcut.visitor;

import com.yournextcut.visitor.dto.CreateVisitorRequest;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VisitorService {

    private final VisitorRepository visitorRepository;

    @Transactional
    public UUID create(CreateVisitorRequest request) {
        Visitor visitor = Visitor.create(
                request.utmSource(), request.utmMedium(), request.utmCampaign(), LocalDateTime.now());
        return visitorRepository.save(visitor).getId();
    }
}
