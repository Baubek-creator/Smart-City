package kz.shymkent.smartcity.complaint.infrastructure;

import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComplaintRepository extends JpaRepository<Complaint, UUID> {

    /** Complaint first, then its task: every change takes the locks in this order. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Complaint c where c.id = :id")
    Optional<Complaint> findForUpdate(@Param("id") UUID id);

    Optional<Complaint> findByReferenceNumber(String referenceNumber);

    Optional<Complaint> findByAnonymousTrackingToken(String anonymousTrackingToken);

    Page<Complaint> findByCitizenIdOrderByCreatedAtDesc(UUID citizenId, Pageable pageable);

    Page<Complaint> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<Complaint> findByDepartmentIdOrderByCreatedAtDesc(UUID departmentId, Pageable pageable);

    Page<Complaint> findByDepartmentIdAndStatusOrderByCreatedAtDesc(UUID departmentId, ComplaintStatus status, Pageable pageable);

    Page<Complaint> findByStatusOrderByCreatedAtDesc(ComplaintStatus status, Pageable pageable);

    @Query(value = """
            select district_id, count(*) from complaint.complaints
            where geolocation is not null and district_id is not null group by district_id
            """, nativeQuery = true)
    List<Object[]> mappedDistrictCounts();

    @Query(value = """
            select * from complaint.complaints where geolocation is not null
              and (cast(:west as double precision) is null or
                   cast(geolocation as geometry) && ST_MakeEnvelope(:west,:south,:east,:north,4326))
              and (:cityWide or department_id = cast(:department as uuid))
              and (cast(:status as text) is null or status = upper(:status))
              and (cast(:category as uuid) is null or category_id = :category)
              and (cast(:district as uuid) is null or district_id = :district)
            """, nativeQuery = true)
    List<Complaint> mapPoints(boolean cityWide, UUID department, String status, UUID category, UUID district,
                              Double west, Double south, Double east, Double north);

    /** Earliest open complaint of the same category nearby: the limits come from system settings. */
    @Query(value = """
            select id from complaint.complaints
            where category_id = :category and status not in ('RESOLVED','REJECTED','CLOSED') and geolocation is not null
              and created_at > now() - interval '1 hour' * coalesce((select cast(value as int) from config.system_settings
                    where key = 'complaint.duplicate_detection.window_hours'), 72)
              and ST_DWithin(geolocation, cast(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) as geography),
                    coalesce((select cast(value as int) from config.system_settings
                    where key = 'complaint.duplicate_detection.radius_meters'), 150))
            order by created_at limit 1
            """, nativeQuery = true)
    Optional<UUID> findNearbyOpen(@Param("category") UUID category, @Param("lat") double lat, @Param("lng") double lng);

    long countByStatus(ComplaintStatus status);

    long countByDepartmentId(UUID departmentId);

    long countByDepartmentIdAndStatus(UUID departmentId, ComplaintStatus status);

    // --- Aggregate stats (mini-project #3 Dashboard, #10 AI Forecast) -------------------
    // Native queries + explicit ::text casts on uuid columns, deliberately, so the JDBC
    // mapping of every returned column is unambiguous (String/Long only) -- see
    // CONTINUATION.md for why this codebase avoids relying on driver-specific UUID
    // auto-mapping in raw Object[] projections.

    @Query(value = "select status, count(*) from complaint.complaints group by 1", nativeQuery = true)
    List<Object[]> countByStatusRaw();

    @Query(value = "select category_id::text, count(*) from complaint.complaints group by 1", nativeQuery = true)
    List<Object[]> countByCategoryRaw();

    @Query(value = "select district_id::text, count(*) from complaint.complaints where district_id is not null group by 1",
            nativeQuery = true)
    List<Object[]> countByDistrictRaw();

    @Query(value = "select to_char(date_trunc('month', created_at AT TIME ZONE 'Asia/Almaty'), 'YYYY-MM'), category_id::text, count(*) "
            + "from complaint.complaints group by 1, 2 order by 1", nativeQuery = true)
    List<Object[]> countByMonthAndCategoryRaw();

    @Query(value = "select c.department_id::text, "
            + "avg(extract(epoch from (sh.changed_at - c.created_at)) / 3600.0), count(distinct c.id) "
            + "from complaint.complaints c "
            + "join complaint.status_history sh on sh.complaint_id = c.id and sh.to_status = 'RESOLVED' "
            + "group by 1", nativeQuery = true)
    List<Object[]> avgResolutionHoursByDepartmentRaw();

    @Query(value = "select count(*) from complaint.complaints where created_at >= :since", nativeQuery = true)
    long countSince(@Param("since") java.time.Instant since);

    // --- Department-scoped siblings of the aggregate queries above ----------------------
    // Same shape, filtered to one department, so DEPARTMENT_HEAD/DEPARTMENT_STAFF dashboards
    // don't leak citywide chart data the way the unscoped queries above would.

    @Query(value = "select status, count(*) from complaint.complaints where department_id = :departmentId group by 1",
            nativeQuery = true)
    List<Object[]> countByStatusRawForDepartment(@Param("departmentId") UUID departmentId);

    @Query(value = "select category_id::text, count(*) from complaint.complaints "
            + "where department_id = :departmentId group by 1", nativeQuery = true)
    List<Object[]> countByCategoryRawForDepartment(@Param("departmentId") UUID departmentId);

    @Query(value = "select district_id::text, count(*) from complaint.complaints "
            + "where district_id is not null and department_id = :departmentId group by 1", nativeQuery = true)
    List<Object[]> countByDistrictRawForDepartment(@Param("departmentId") UUID departmentId);

    @Query(value = "select to_char(date_trunc('month', created_at AT TIME ZONE 'Asia/Almaty'), 'YYYY-MM'), category_id::text, count(*) "
            + "from complaint.complaints where department_id = :departmentId group by 1, 2 order by 1", nativeQuery = true)
    List<Object[]> countByMonthAndCategoryRawForDepartment(@Param("departmentId") UUID departmentId);

    @Query(value = "select c.department_id::text, "
            + "avg(extract(epoch from (sh.changed_at - c.created_at)) / 3600.0), count(distinct c.id) "
            + "from complaint.complaints c "
            + "join complaint.status_history sh on sh.complaint_id = c.id and sh.to_status = 'RESOLVED' "
            + "where c.department_id = :departmentId "
            + "group by 1", nativeQuery = true)
    List<Object[]> avgResolutionHoursForDepartment(@Param("departmentId") UUID departmentId);
}
