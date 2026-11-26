import in.railease.dao.*;
import in.railease.model.*;
import java.util.List;
import java.util.concurrent.*;
import java.sql.SQLException;

class SeatRace {
    public static void main(String[] args) throws Exception {
        var ownerRow = Database.list("SELECT user_id,name FROM users WHERE email='passenger@railease.example'").get(0);
        User owner = new User((int) ownerRow.get("user_id"), (String) ownerRow.get("name"), "PASSENGER");
        var slot = Database.list("""
            SELECT sch.schedule_id,s.seat_id FROM train_schedules sch JOIN seats s USING(train_id)
            LEFT JOIN booking_passengers bp ON bp.schedule_id=sch.schedule_id AND bp.active_seat=s.seat_id
            WHERE sch.departure_time>CURRENT_TIMESTAMP AND bp.active_seat IS NULL ORDER BY sch.journey_date,s.seat_id LIMIT 1
            """).get(0);
        int schedule = (int) slot.get("schedule_id"), seat = (int) slot.get("seat_id");
        var dao = new BookingDao();
        var barrier = new CyclicBarrier(2);
        Callable<String> claim = () -> {
            barrier.await();
            try {
                return dao.book(owner,owner.id(),schedule,List.of(new Passenger("Race Test",22,"OTHER",seat)),"UPI");
            } catch (SQLException e) {
                if ("23000".equals(e.getSQLState())) return "conflict";
                throw e;
            }
        };
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(claim);
            var second = pool.submit(claim);
            String a = first.get(30,TimeUnit.SECONDS), b = second.get(30,TimeUnit.SECONDS);
            if (a.equals("conflict") == b.equals("conflict")) throw new AssertionError("Expected one winner.");
            String winner = a.equals("conflict") ? b : a;
            dao.change(owner,winner,false);
            System.out.println("PASS: exactly one simultaneous claim succeeded and its seat was released.");
        } finally { pool.shutdownNow(); }
    }
}
