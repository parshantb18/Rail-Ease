package in.railease.dao;

import in.railease.model.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import static in.railease.dao.Database.*;

public final class BookingDao {
    private static final String BOOKINGS = """
        SELECT b.*,u.name AS customer, t.train_number,t.train_name,sch.journey_date,sch.departure_time,sch.arrival_time,(sch.departure_time > CURRENT_TIMESTAMP) AS upcoming,
          src.station_code AS origin,dst.station_code AS destination,p.transaction_id,p.payment_status,p.payment_method
        FROM bookings b JOIN users u USING(user_id)
        JOIN train_schedules sch ON sch.schedule_id=b.schedule_id JOIN trains t ON t.train_id=b.train_id
        JOIN stations src ON src.station_id=sch.source_station_id JOIN stations dst ON dst.station_id=sch.destination_station_id
        LEFT JOIN payments p USING(booking_id)
        """;

    public String book(User actor, int customer, int schedule, List<Passenger> passengers, String method) throws SQLException {
        if ((!actor.admin() && customer != actor.id()) || passengers.isEmpty() || passengers.size() > 6
                || passengers.stream().map(Passenger::seatId).distinct().count() != passengers.size())
            throw new IllegalArgumentException("Select one distinct seat per passenger, up to six passengers.");
        var ordered = passengers.stream().sorted(Comparator.comparingInt(Passenger::seatId)).toList();
        return transaction(c -> {
            var trip = lockSchedule(c, schedule);
            var owners = query(c, "SELECT user_id FROM users WHERE user_id=? AND role='PASSENGER' AND active=TRUE FOR UPDATE", customer);
            if (owners.isEmpty()) throw new IllegalArgumentException("Choose an active passenger account.");
            int train = (int) trip.get("train_id");
            var total = ((BigDecimal) trip.get("fare")).multiply(BigDecimal.valueOf(ordered.size()));
            String pnr = "RE" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase(Locale.ROOT);
            int id = insert(c, """
                INSERT INTO bookings(user_id,schedule_id,train_id,booking_reference,total_amount,status)
                VALUES(?,?,?,?,?,'CONFIRMED')
                """, customer, schedule, train, pnr, total);
            for (Passenger passenger : ordered) {
                if (query(c, "SELECT seat_id FROM seats WHERE seat_id=? AND train_id=?", passenger.seatId(), train).isEmpty())
                    throw new IllegalArgumentException("A selected seat does not belong to this train.");
                execute(c, """
                    INSERT INTO booking_passengers(booking_id,schedule_id,train_id,passenger_name,age,gender,seat_id,active)
                    VALUES(?,?,?,?,?,?,?,TRUE)
                    """, id, schedule, train, passenger.name(), passenger.age(), passenger.gender(), passenger.seatId());
            }
            execute(c, "INSERT INTO payments(booking_id,transaction_id,amount,payment_method,payment_status) VALUES(?,?,?,?,'SUCCESS')",
                    id, "SIM-" + UUID.randomUUID(), total, method);
            audit(c, id, actor.id(), null, "CONFIRMED", actor.admin() ? "Admin-assisted booking" : "Passenger booking");
            return pnr;
        });
    }

    private Map<String,Object> lockSchedule(Connection c, int schedule) throws SQLException {
        var rows = query(c, """
            SELECT train_id,fare FROM train_schedules
            WHERE schedule_id=? AND status='SCHEDULED' AND departure_time>CURRENT_TIMESTAMP FOR UPDATE
            """, schedule);
        if (rows.isEmpty()) throw new IllegalArgumentException("This schedule is closed for changes.");
        return rows.get(0);
    }

    public Object recent() throws SQLException {
        return list(BOOKINGS + " ORDER BY b.booking_date DESC,b.booking_id DESC LIMIT 6");
    }

    public Object history(User user) throws SQLException {
        String order = " ORDER BY b.booking_date DESC,b.booking_id DESC";
        return user.admin() ? list(BOOKINGS + order) : list(BOOKINGS + " WHERE b.user_id=?" + order, user.id());
    }

    public Map<String,Object> ticket(User actor, String pnr) throws SQLException {
        var rows = list(BOOKINGS + " WHERE booking_reference=? AND (? OR b.user_id=?)", pnr, actor.admin(), actor.id());
        if (rows.isEmpty()) throw new IllegalArgumentException("Booking was not found.");
        return rows.get(0);
    }

    public Object passengers(int id) throws SQLException {
        return list("""
            SELECT passenger_name,age,gender,coach_number,seat_number,berth_type
            FROM booking_passengers JOIN seats USING(seat_id)
            WHERE booking_id=? ORDER BY booking_passenger_id
            """, id);
    }

    public Object audit(int id) throws SQLException {
        return list("""
            SELECT old_status,new_status,name,remarks,action_date FROM booking_status_history
            JOIN users ON actor_id=user_id WHERE booking_id=? ORDER BY history_id DESC
            """, id);
    }

    public void change(User actor, String pnr, boolean restore) throws SQLException {
        var ticket = ticket(actor, pnr);
        int id = (int) ticket.get("booking_id");
        if (restore && !actor.admin()) throw new IllegalArgumentException("Administrator approval is required.");
        transaction(c -> {
            lockSchedule(c, (int) ticket.get("schedule_id"));
            String old = (String) query(c, "SELECT status FROM bookings WHERE booking_id=? FOR UPDATE", id).get(0).get("status");
            String next = restore ? "CONFIRMED" : "CANCELLED";
            if (next.equals(old)) return null;
            if (restore && !"CANCELLED".equals(old)) throw new IllegalArgumentException("Only cancelled bookings can be restored.");
            execute(c, "UPDATE booking_passengers SET active=? WHERE booking_id=?", restore, id);
            execute(c, "UPDATE bookings SET status=? WHERE booking_id=?", next, id);
            execute(c, "UPDATE payments SET payment_status=? WHERE booking_id=?", restore ? "SUCCESS" : "REFUNDED", id);
            audit(c, id, actor.id(), old, next, restore ? "Restored by administrator" : "Ticket cancelled");
            return null;
        });
    }

    private void audit(Connection c, int booking, int actor, String old, String next, String remarks) throws SQLException {
        execute(c, "INSERT INTO booking_status_history(booking_id,actor_id,old_status,new_status,remarks) VALUES(?,?,?,?,?)",
                booking, actor, old, next, remarks);
    }
}
