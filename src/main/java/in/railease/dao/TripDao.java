package in.railease.dao;

import java.sql.SQLException;
import java.time.LocalDate;
import static in.railease.dao.Database.list;

public final class TripDao {
    private static final String TRIPS = """
        SELECT sch.*,t.train_name,t.train_number,t.train_type,src.station_code AS origin,dst.station_code AS destination,
          (SELECT COUNT(*) FROM seats s WHERE s.train_id=t.train_id AND NOT EXISTS
            (SELECT 1 FROM booking_passengers bp WHERE bp.schedule_id=sch.schedule_id AND bp.active_seat=s.seat_id)) available
        FROM train_schedules sch JOIN trains t USING(train_id)
        JOIN stations src ON src.station_id=sch.source_station_id
        JOIN stations dst ON dst.station_id=sch.destination_station_id
        """;

    public java.util.List<java.util.Map<String,Object>> featured() throws SQLException {
        return list(TRIPS + """
            WHERE sch.schedule_id IN (
                SELECT MIN(schedule_id) FROM train_schedules
                WHERE status='SCHEDULED' AND departure_time>CURRENT_TIMESTAMP
                GROUP BY train_id, source_station_id, destination_station_id
            )
            ORDER BY sch.departure_time LIMIT 6
            """);
    }

    public Object popularRoutes() throws SQLException {
        return list("""
            SELECT src.station_code AS origin, dst.city AS city, dst.station_code AS destination,
                   sch.source_station_id, sch.destination_station_id,
                   MIN(CASE WHEN sch.status='SCHEDULED' AND sch.departure_time>CURRENT_TIMESTAMP
                            THEN sch.journey_date END) AS journey_date,
                   COUNT(b.booking_id) AS confirmed_bookings
            FROM train_schedules sch
            JOIN stations src ON src.station_id=sch.source_station_id
            JOIN stations dst ON dst.station_id=sch.destination_station_id
            LEFT JOIN bookings b ON b.schedule_id=sch.schedule_id AND b.status='CONFIRMED'
            GROUP BY src.station_code,dst.city,dst.station_code,sch.source_station_id,sch.destination_station_id
            HAVING journey_date IS NOT NULL
            ORDER BY confirmed_bookings DESC,journey_date,origin,destination LIMIT 6
            """);
    }

    public Object stations() throws SQLException {
        return list("SELECT * FROM stations ORDER BY station_name");
    }

    public java.util.List<java.util.Map<String,Object>> search(int source, int destination, LocalDate date) throws SQLException {
        return list(TRIPS + """
            WHERE source_station_id=? AND destination_station_id=? AND journey_date=?
              AND departure_time>CURRENT_TIMESTAMP AND status='SCHEDULED'
            ORDER BY departure_time
            """, source, destination, date);
    }

    public java.util.List<java.util.Map<String,Object>> nextDepartures(int source, int destination, LocalDate date)
            throws SQLException {
        return list(TRIPS + """
            WHERE source_station_id=? AND destination_station_id=? AND journey_date>?
              AND departure_time>CURRENT_TIMESTAMP AND status='SCHEDULED'
            ORDER BY departure_time
            LIMIT 5
            """, source, destination, date);
    }

    public java.util.Map<String,Object> detail(int schedule) throws SQLException {
        var rows = list(TRIPS + " WHERE schedule_id=?", schedule);
        if (rows.isEmpty()) throw new IllegalArgumentException("Schedule was not found.");
        return rows.get(0);
    }

    public Object route(int train) throws SQLException {
        return list("""
            SELECT stop_number,station_name,station_code,arrival_time,departure_time
            FROM train_routes JOIN stations USING(station_id) WHERE train_id=? ORDER BY stop_number
            """, train);
    }

    public Object seats(int schedule) throws SQLException {
        return list("""
            SELECT s.*, bp.active_seat IS NULL AS available
            FROM train_schedules sch JOIN seats s USING(train_id)
            LEFT JOIN booking_passengers bp ON bp.schedule_id=sch.schedule_id AND bp.active_seat=s.seat_id
            WHERE sch.schedule_id=? ORDER BY s.coach_number,LENGTH(s.seat_number),s.seat_number
            """, schedule);
    }
}
