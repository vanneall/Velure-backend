package com.points.velurebackend.video.internal.data.entities

import com.points.velurebackend.video.internal.domain.models.VideoStatus
import com.points.velurebackend.video.internal.domain.models.VideoPreviewStatus
import com.points.velurebackend.video.internal.domain.models.VideoPurpose
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "videos")
internal class VideoEntity(
    @Id
    @Column(name = "id", nullable = false)
    var id: UUID,

    @Column(name = "object_key", nullable = false, unique = true, length = 512)
    var objectKey: String,

    @Column(name = "s3_upload_id", length = 512)
    var s3UploadId: String?,

    @Column(name = "original_name", nullable = false)
    var originalName: String,

    @Column(name = "title", nullable = false)
    var title: String,

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    var description: String,

    @Column(name = "release_year", nullable = false)
    var releaseYear: Int,

    @Column(name = "age_rating", nullable = false)
    var ageRating: Int,

    @ManyToMany
    @JoinTable(
        name = "video_genres",
        joinColumns = [JoinColumn(name = "video_id")],
        inverseJoinColumns = [JoinColumn(name = "genre_id")]
    )
    var genres: MutableSet<GenreEntity>,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tags", nullable = false, columnDefinition = "jsonb")
    var tags: List<String>,

    @Column(name = "content_type", nullable = false, length = 100)
    var contentType: String,

    @Column(name = "size_bytes", nullable = false)
    var sizeBytes: Long,

    @Column(name = "duration_seconds")
    var durationSeconds: Long?,

    @Column(name = "preview_object_key", length = 512)
    var previewObjectKey: String?,

    @Column(name = "film_cover_url", columnDefinition = "TEXT")
    var filmCoverUrl: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 16)
    var purpose: VideoPurpose = VideoPurpose.FILM,

    @Column(name = "teaser_video_id")
    var teaserVideoId: UUID? = null,

    @Column(name = "teaser_youtube_url", columnDefinition = "TEXT")
    var teaserYoutubeUrl: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "preview_status", nullable = false, length = 32)
    var previewStatus: VideoPreviewStatus,

    @Column(name = "hls_manifest_object_key", length = 512)
    var hlsManifestObjectKey: String?,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    var status: VideoStatus,

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant
)
