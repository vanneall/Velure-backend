package com.points.velurebackend.video.internal.domain.services

import com.points.velurebackend.video.internal.domain.events.VideoProcessingRequested
import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.repositories.VideoRepository
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
internal class VideoProcessingRecovery(
    private val repository: VideoRepository,
    private val eventPublisher: ApplicationEventPublisher
) {

    @EventListener(ApplicationReadyEvent::class)
    fun resumeInterruptedProcessing() {
        repository.findByStatus(VideoStatus.PROCESSING).forEach { video ->
            eventPublisher.publishEvent(VideoProcessingRequested(video.id))
        }
    }
}
