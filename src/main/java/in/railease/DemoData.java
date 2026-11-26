package in.railease;

import in.railease.dao.*;
import in.railease.model.*;
import java.util.List;

public final class DemoData {
    private DemoData() {}

    public static void main(String[] args) throws Exception {
        String password = System.getenv("RAILEASE_DEMO_PASSWORD");
        if (password == null || password.length() < 12 || password.length() > 128)
            throw new IllegalArgumentException("Supply a local demonstration password of 12–128 characters.");
        var users = new UserDao();
        var bookings = new BookingDao();
        var stations = Database.list("SELECT schedule_id FROM train_schedules JOIN trains USING(train_id) WHERE train_number='12011' AND departure_time>CURRENT_TIMESTAMP ORDER BY departure_time LIMIT 1");
        if (stations.isEmpty()) throw new IllegalArgumentException("Load future sample schedules before creating demo bookings.");
        int schedule = (int) stations.get(0).get("schedule_id");
        var seats = Database.list("""
            SELECT s.seat_id FROM train_schedules sch JOIN seats s USING(train_id)
            LEFT JOIN booking_passengers bp ON bp.schedule_id=sch.schedule_id AND bp.active_seat=s.seat_id
            WHERE sch.schedule_id=? AND bp.active_seat IS NULL ORDER BY s.seat_id LIMIT 3
            """,schedule);
        if (seats.size()<3) throw new IllegalArgumentException("The demo train needs at least three free seats.");
        users.create("Asha Mehta","passenger@railease.example",password,"PASSENGER");
        users.create("RailEase Demo Admin","admin@railease.example",password,"ADMIN");
        User passenger = users.login("passenger@railease.example",password,"PASSENGER");
        User admin = users.login("admin@railease.example",password,"ADMIN");
        String confirmed = bookings.book(passenger,passenger.id(),schedule,List.of(
                new Passenger("Asha Mehta",21,"FEMALE",(int) seats.get(0).get("seat_id")),
                new Passenger("Dev Mehta",24,"MALE",(int) seats.get(1).get("seat_id"))),"UPI");
        bookings.change(admin,confirmed,false);
        bookings.change(admin,confirmed,true);
        String cancelled = bookings.book(admin,passenger.id(),schedule,List.of(
                new Passenger("Ira Shah",22,"FEMALE",(int) seats.get(2).get("seat_id"))),"CARD");
        bookings.change(admin,cancelled,false);
        System.out.println("Demo accounts and two bookings created.");
    }
}
