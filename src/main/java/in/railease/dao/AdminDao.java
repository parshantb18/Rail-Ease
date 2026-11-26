package in.railease.dao;

import java.sql.SQLException;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static in.railease.dao.Database.*;

public final class AdminDao {
    public record Field(String key, String label, String type, boolean required, List<String> choices) {
        public String getKey() { return key; }
        public String getLabel() { return label; }
        public String getType() { return type; }
        public boolean isRequired() { return required; }
        public List<String> getChoices() { return choices; }
    }

    public enum Entity {
        USERS("users","user_id", field("name","Name","text"), field("email","Email","email"), choice("active","Account state","true","false")),
        TRAINS("trains","train_id",field("train_number","Number","text"),field("train_name","Name","text"),field("train_type","Type","text")),
        STATIONS("stations","station_id",field("station_code","Code","text"),field("station_name","Name","text"),field("city","City","text")),
        ROUTES("train_routes","route_id", field("train_id","Train","trains"),field("station_id","Station","stations"),
                field("stop_number","Stop order","number"),optional("arrival_time","Arrival","time"),optional("departure_time","Departure","time")),
        SCHEDULES("train_schedules","schedule_id",field("train_id","Train","trains"),field("source_station_id","Origin","stations"),
                field("destination_station_id","Destination","stations"),field("departure_time","Departure","datetime-local"),
                field("arrival_time","Arrival","datetime-local"),field("fare","Fare per person","decimal"),
                choice("status","Status","SCHEDULED","CANCELLED","COMPLETED")),
        SEATS("seats","seat_id",field("train_id","Train","trains"),field("coach_number","Coach","text"),field("seat_number","Seat","text"),
                choice("berth_type","Berth","LOWER","MIDDLE","UPPER","SIDE_LOWER","SIDE_UPPER","SEAT"));

        final String table, id;
        final List<Field> fields;
        Entity(String table, String id, Field... fields) {
            this.table = table;
            this.id = id;
            this.fields = List.of(fields);
        }
        public List<Field> getFields() { return fields; }
        public String getKey() { return name().toLowerCase(Locale.ROOT); }
        String columns() { return String.join(",", fields.stream().map(Field::key).toList()); }
    }

    private static Field field(String key,String label,String type) { return new Field(key,label,type,true,List.of()); }
    private static Field optional(String key,String label,String type) { return new Field(key,label,type,false,List.of()); }
    private static Field choice(String key,String label,String... choices) { return new Field(key,label,"choice",true,List.of(choices)); }

    public Object rows(Entity entity) throws SQLException {
        return list("SELECT " + entity.id + " AS id," + entity.columns()
                + (entity == Entity.USERS ? ",role" : "") + " FROM " + entity.table + " ORDER BY id");
    }

    public Object options(String type) throws SQLException {
        return switch (type) {
            case "stations" -> list("SELECT station_id AS id, CONCAT(station_code,' · ',station_name) AS label FROM stations ORDER BY station_code");
            case "trains" -> list("SELECT train_id AS id, CONCAT(train_number,' · ',train_name) AS label FROM trains ORDER BY train_number");
            case "customers" -> list("SELECT user_id AS id, CONCAT(name,' · ',email) AS label FROM users WHERE active=TRUE AND role='PASSENGER' ORDER BY name");
            default -> throw new IllegalArgumentException("Unknown option list.");
        };
    }

    public Object stats() throws SQLException {
        return list("""
            SELECT (SELECT COUNT(*) FROM users) AS users,
            (SELECT COUNT(*) FROM booking_passengers) AS passengers,
            (SELECT COUNT(*) FROM train_schedules) AS schedules,
            (SELECT COUNT(*) FROM trains) AS trains,(SELECT COUNT(*) FROM stations) AS stations,
            (SELECT COUNT(*) FROM bookings) AS bookings,(SELECT COUNT(*) FROM bookings WHERE status='CONFIRMED') AS confirmed,
            (SELECT COUNT(*) FROM bookings WHERE status='CANCELLED') AS cancelled,
            (SELECT COALESCE(SUM(amount),0) FROM payments WHERE payment_status='SUCCESS') AS revenue
            """).get(0);
    }

    public Object trends() throws SQLException {
        return list("""
            WITH RECURSIVE days(day) AS (
                SELECT CURRENT_DATE - INTERVAL 6 DAY UNION ALL
                SELECT day + INTERVAL 1 DAY FROM days WHERE day<CURRENT_DATE
            )
            SELECT DATE_FORMAT(day,'%a, %d %b') AS label, COUNT(b.booking_id) AS total
            FROM days LEFT JOIN bookings b ON b.booking_date >= day AND b.booking_date < day + INTERVAL 1 DAY
            GROUP BY day ORDER BY day
            """);
    }

    public Object occupancy() throws SQLException {
        return list("""
            SELECT t.train_name,s.journey_date,
              (SELECT COUNT(*) FROM seats x WHERE x.train_id=s.train_id) AS capacity,
              (SELECT COUNT(*) FROM booking_passengers p WHERE p.schedule_id=s.schedule_id AND p.active_seat IS NOT NULL) AS occupied
            FROM train_schedules s JOIN trains t USING(train_id)
            WHERE s.status='SCHEDULED' AND s.departure_time>CURRENT_TIMESTAMP
            ORDER BY s.departure_time LIMIT 6
            """);
    }

    public Object payments() throws SQLException {
        return list("""
            SELECT b.booking_reference,u.name,p.* FROM payments p JOIN bookings b USING(booking_id)
            JOIN users u ON u.user_id=b.user_id ORDER BY payment_date DESC,payment_id DESC
            """);
    }

    public void save(Entity entity, Integer id, boolean delete, Map<String,String> data) throws SQLException {
        if (entity == Entity.USERS && (id == null || delete))
            throw new IllegalArgumentException("User accounts are managed by editing their profile or account state.");
        transaction(c -> {
            if (entity == Entity.USERS && query(c, "SELECT user_id FROM users WHERE user_id=? AND role='PASSENGER' FOR UPDATE", id).isEmpty())
                throw new IllegalArgumentException("Only passenger accounts can be edited here.");
            if (entity == Entity.SCHEDULES && id != null) {
                query(c,"SELECT schedule_id FROM train_schedules WHERE schedule_id=? FOR UPDATE",id);
                if (!query(c,"SELECT booking_id FROM bookings WHERE schedule_id=? LIMIT 1",id).isEmpty())
                    throw new IllegalArgumentException("Schedules with booking history are locked.");
            }
            if (delete) {
                execute(c,"DELETE FROM " + entity.table + " WHERE " + entity.id + "=?",id);
                return null;
            }
            var args = new ArrayList<Object>();
            var assignments = new ArrayList<String>();
            for (var field : entity.fields) {
                args.add(value(field,data.get(field.key)));
                assignments.add(field.key + "=?");
            }
            if (entity == Entity.SCHEDULES) {
                LocalDateTime departure = (LocalDateTime) args.get(3);
                LocalDateTime arrival = (LocalDateTime) args.get(4);
                if (!arrival.isAfter(departure) || query(c, """
                    SELECT a.route_id FROM train_routes a JOIN train_routes b ON a.train_id=b.train_id
                    WHERE a.train_id=? AND a.station_id=? AND b.station_id=? AND a.stop_number<b.stop_number
                    """,args.get(0),args.get(1),args.get(2)).isEmpty())
                    throw new IllegalArgumentException("Select route stops in order and an arrival after departure.");
                assignments.add("journey_date=?");
                args.add(departure.toLocalDate());
            }
            String sql;
            if (id == null) sql = "INSERT INTO " + entity.table + " SET " + String.join(",",assignments);
            else {
                sql = "UPDATE " + entity.table + " SET " + String.join(",",assignments) + " WHERE " + entity.id + "=?";
                args.add(id);
            }
            execute(c,sql,args.toArray());
            return null;
        });
    }

    private Object value(Field field,String value) {
        if (value == null || value.isBlank()) {
            if (!field.required) return null;
            throw new IllegalArgumentException(field.label + " is required.");
        }
        if (value.length() > 100) throw new IllegalArgumentException(field.label + " is too long.");
        return switch (field.type) {
            case "choice" -> {
                if (!field.choices.contains(value)) throw new IllegalArgumentException("Invalid " + field.label);
                yield field.key.equals("active") ? Boolean.valueOf(value) : value;
            }
            case "number", "trains", "stations" -> {
                int number = Integer.parseInt(value);
                if (number <= 0) throw new IllegalArgumentException(field.label + " must be positive.");
                yield number;
            }
            case "decimal" -> {
                var fare = new BigDecimal(value);
                if (fare.scale()>2 || fare.signum()<0 || fare.compareTo(new BigDecimal("100000"))>0)
                    throw new IllegalArgumentException("Enter a fare between 0 and 100000 with up to two decimals.");
                yield fare;
            }
            case "datetime-local" -> LocalDateTime.parse(value);
            case "time" -> LocalTime.parse(value);
            case "email" -> {
                if (!value.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("Enter a valid email.");
                yield value.toLowerCase(Locale.ROOT);
            }
            default -> value;
        };
    }
}
