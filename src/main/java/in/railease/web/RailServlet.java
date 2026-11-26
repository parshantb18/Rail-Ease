package in.railease.web;

import in.railease.dao.*;
import in.railease.dao.AdminDao.Entity;
import in.railease.model.*;
import in.railease.security.Passwords;
import in.railease.security.RegistrationVerification;
import in.railease.security.RegistrationVerification.Pending;
import in.railease.security.VerificationDelivery;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@WebServlet(urlPatterns={"/app","/app/*"})
public final class RailServlet extends HttpServlet {
    private final UserDao users = new UserDao();
    private final TripDao trips = new TripDao();
    private final BookingDao bookings = new BookingDao();
    private final AdminDao admin = new AdminDao();
    private final RegistrationVerification verification = new RegistrationVerification();
    private final VerificationDelivery delivery = new VerificationDelivery();
    private static final String PENDING_REGISTRATION = "pendingRegistration";
    private static final ZoneId RAIL_ZONE = ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter JOURNEY_TIME =
            DateTimeFormatter.ofPattern("EEE, d MMM uuuu · HH:mm", Locale.ENGLISH);

    private Map<String,Object> withJourneyTimes(Map<String,Object> row) {
        var display = new LinkedHashMap<>(row);
        display.put("departure_label", JOURNEY_TIME.format((LocalDateTime) row.get("departure_time")));
        var arrival = (LocalDateTime) row.get("arrival_time");
        display.put("arrival_label", JOURNEY_TIME.format(arrival));
        long minutes = Duration.between((LocalDateTime) row.get("departure_time"), arrival).toMinutes();
        display.put("duration_label", (minutes / 60) + "h " + (minutes % 60) + "m");
        return display;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        res.setHeader("Cache-Control","no-store");
        res.setHeader("Content-Security-Policy","default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'");
        res.setHeader("X-Content-Type-Options","nosniff");
        String path = req.getPathInfo() == null ? "/" : req.getPathInfo();
        boolean post = "POST".equals(req.getMethod());
        if (!post && !"GET".equals(req.getMethod()) && !"HEAD".equals(req.getMethod())) {
            res.sendError(405);
            return;
        }
        req.setAttribute("app", req.getContextPath() + "/app");
        HttpSession session = req.getSession();
        String token;
        synchronized (session) {
            token = (String) session.getAttribute("csrf");
            if (token == null) {
                token = UUID.randomUUID().toString();
                session.setAttribute("csrf",token);
            }
        }
        if (post && !token.equals(req.getParameter("csrf"))) {
            res.sendError(403);
            return;
        }
        try {
            Integer userId = (Integer) session.getAttribute("userId");
            User user = userId == null ? null : users.current(userId);
            req.setAttribute("signedIn", user != null);
            req.setAttribute("isAdmin", user != null && user.admin());
            req.setAttribute("name", user == null ? "" : user.name());
            boolean publicPage = ("/".equals(path) && !post) || Set.of("/login","/register","/verify","/verify/resend","/admin/login").contains(path);
            if (!publicPage && user == null) redirect(req,res,path.startsWith("/admin") ? "/admin/login" : "/login");
            else if (!publicPage && path.startsWith("/admin") && !user.admin()) res.sendError(403);
            else if (post) submit(path, req, res, user);
            else display(path, req, res, user);
        } catch (IllegalArgumentException | DateTimeException e) {
            problem(req,res,400,e instanceof NumberFormatException || e instanceof DateTimeException ? "Check the numbers and dates entered." : e.getMessage());
        } catch (SQLException e) {
            if ("23000".equals(e.getSQLState())) {
                String message = path.equals("/book") || path.equals("/restore")
                        ? "A selected seat is no longer available. Open the seat map again."
                        : "That value already exists or this record is in use.";
                problem(req,res,409,message);
            } else if (e.getErrorCode()==3819 || e.getErrorCode()==1406) {
                problem(req,res,400,"A value falls outside the allowed range or length.");
            } else {
                log("Database request failed",e);
                problem(req,res,503,"RailEase could not complete this database request.");
            }
        }
    }

    private void display(String path, HttpServletRequest req, HttpServletResponse res, User user)
            throws SQLException, ServletException, IOException {
        switch (path) {
            case "/login", "/admin/login", "/register" -> {
                if (user != null) { redirect(req,res,user.admin()?"/admin":"/"); return; }
                req.setAttribute("registration",path.equals("/register"));
                req.setAttribute("adminLogin",path.equals("/admin/login"));
                req.setAttribute("formPath",path);
                String onward = req.getParameter("schedule");
                if (!path.equals("/admin/login") && onward != null && onward.matches("[1-9][0-9]{0,8}"))
                    req.setAttribute("onwardSchedule",onward);
                view(req,res,"auth");
            }
            case "/verify" -> {
                if (user != null) { redirect(req,res,user.admin()?"/admin":"/"); return; }
                var pending = (Pending) req.getSession().getAttribute(PENDING_REGISTRATION);
                if (pending == null) redirect(req,res,"/register");
                else verificationPage(req,res,pending,null,200);
            }
            case "/" -> {
                req.setAttribute("stations", trips.stations());
                req.setAttribute("today", LocalDate.now(RAIL_ZONE));
                req.setAttribute("tomorrow", LocalDate.now(RAIL_ZONE).plusDays(1));
                if (req.getParameter("date") != null) {
                    int source = positive(req,"source"), destination = positive(req,"destination");
                    LocalDate date = LocalDate.parse(required(req,"date",10));
                    if (source == destination || date.isBefore(LocalDate.now(RAIL_ZONE)))
                        throw new IllegalArgumentException("Choose different stations and today or a future date.");
                    var results = trips.search(source,destination,date);
                    if (results.isEmpty()) {
                        results = trips.nextDepartures(source,destination,date);
                        req.setAttribute("alternateDates", !results.isEmpty());
                    }
                    req.setAttribute("results", results.stream().map(this::withJourneyTimes).toList());
                    req.setAttribute("searched",true);
                } else {
                    req.setAttribute("featured",trips.featured().stream().map(this::withJourneyTimes).toList());
                    req.setAttribute("popularRoutes",trips.popularRoutes());
                }
                view(req,res,"search");
            }
            case "/trip" -> {
                int schedule = positive(req,"schedule");
                var trip = trips.detail(schedule);
                req.setAttribute("trip",withJourneyTimes(trip));
                req.setAttribute("route",trips.route((int) trip.get("train_id")));
                req.setAttribute("seats",trips.seats(schedule));
                req.setAttribute("open", "SCHEDULED".equals(trip.get("status"))
                        && ((LocalDateTime) trip.get("departure_time")).isAfter(LocalDateTime.now(RAIL_ZONE)));
                if (user.admin()) req.setAttribute("customers",admin.options("customers"));
                view(req,res,"trip");
            }
            case "/bookings" -> {
                req.setAttribute("bookings",bookings.history(user));
                view(req,res,"bookings");
            }
            case "/ticket" -> {
                var ticket = bookings.ticket(user,required(req,"pnr",20));
                int id = (int) ticket.get("booking_id");
                req.setAttribute("ticket",withJourneyTimes(ticket));
                if (ticket.get("booking_reference").equals(req.getSession().getAttribute("newTicket"))) {
                    req.setAttribute("bookingConfirmed",true);
                    req.getSession().removeAttribute("newTicket");
                }
                req.setAttribute("passengers",bookings.passengers(id));
                req.setAttribute("audit",bookings.audit(id));
                req.setAttribute("future",((LocalDateTime) ticket.get("departure_time")).isAfter(LocalDateTime.now(RAIL_ZONE)));
                view(req,res,"ticket");
            }
            case "/admin" -> {
                req.setAttribute("stats",admin.stats());
                req.setAttribute("trends",admin.trends());
                req.setAttribute("occupancy",admin.occupancy());
                req.setAttribute("recentBookings",bookings.recent());
                view(req,res,"dashboard");
            }
            case "/admin/payments" -> {
                req.setAttribute("stats",admin.stats());
                req.setAttribute("payments",admin.payments());
                view(req,res,"payments");
            }
            case "/admin/manage" -> {
                Entity entity = entity(req);
                req.setAttribute("entity",entity);
                req.setAttribute("rows",admin.rows(entity));
                req.setAttribute("stations",admin.options("stations"));
                req.setAttribute("trains",admin.options("trains"));
                view(req,res,"manage");
            }
            default -> res.sendError(404);
        }
    }

    private void submit(String path, HttpServletRequest req, HttpServletResponse res, User user)
            throws SQLException, ServletException, IOException {
        switch (path) {
            case "/login", "/admin/login" -> {
                if (user != null) { redirect(req,res,user.admin()?"/admin":"/"); return; }
                String role = path.equals("/admin/login") ? "ADMIN" : "PASSENGER";
                User loggedIn = users.login(email(req),password(req),role);
                if (loggedIn == null) {
                    problem(req,res,401,"Sign-in failed. Check your email, password and account type.");
                    return;
                }
                req.getSession().invalidate();
                req.getSession(true).setAttribute("userId", loggedIn.id());
                String onward = req.getParameter("schedule");
                redirect(req,res,loggedIn.admin()?"/admin":
                        onward != null && onward.matches("[1-9][0-9]{0,8}") ? "/trip?schedule="+onward : "/");
            }
            case "/register" -> {
                if (user != null) { redirect(req,res,"/"); return; }
                String password = password(req);
                if (password.length()<12) throw new IllegalArgumentException("Use at least 12 characters for your password.");
                String name = required(req,"name",100);
                String address = email(req);
                HttpSession session = req.getSession();
                synchronized (session) {
                    var previous = (Pending) session.getAttribute(PENDING_REGISTRATION);
                    if (previous != null && !previous.canResend(Instant.now())) {
                        verificationPage(req,res,previous,"Wait 60 seconds before sending another code.",429);
                        return;
                    }
                    if (!verification.allowSend(req.getRemoteAddr(),address,Instant.now())) {
                        problem(req,res,429,"Too many verification requests. Try again in a few minutes.");
                        return;
                    }
                    var pending = new Pending(name,address,Passwords.hash(password));
                    if (sendCode(req,res,pending)) {
                        session.setAttribute(PENDING_REGISTRATION,pending);
                        redirect(req,res,"/verify");
                    }
                }
            }
            case "/verify", "/verify/resend" -> {
                if (user != null) { redirect(req,res,user.admin()?"/admin":"/"); return; }
                verifyRegistration(path,req,res);
            }
            case "/logout" -> {
                req.getSession().invalidate();
                redirect(req,res,"/login");
            }
            case "/book" -> {
                int customer = user.admin() ? positive(req,"customer") : user.id();
                int schedule = positive(req,"schedule");
                var passengers = new ArrayList<Passenger>();
                int count = positive(req,"count");
                if (count>6) throw new IllegalArgumentException("Book up to six passengers.");
                for (int i=1; i<=count; i++) {
                    int age = Integer.parseInt(required(req,"age"+i,3));
                    String gender = required(req,"gender"+i,6);
                    if (age<0 || age>125 || !Set.of("MALE","FEMALE","OTHER").contains(gender))
                        throw new IllegalArgumentException("Check passenger age and gender.");
                    passengers.add(new Passenger(required(req,"name"+i,100),age,gender,positive(req,"seat"+i)));
                }
                String payment = required(req,"payment",11);
                if (!Set.of("UPI","CARD","NET_BANKING").contains(payment)) throw new IllegalArgumentException("Choose a payment method.");
                String pnr = bookings.book(user,customer,schedule,passengers,payment);
                req.getSession().setAttribute("newTicket",pnr);
                redirect(req,res,"/ticket?pnr="+pnr);
            }
            case "/cancel", "/restore" -> {
                String pnr = required(req,"pnr",20);
                if (!pnr.matches("[A-Z0-9]{1,20}")) throw new IllegalArgumentException("Invalid PNR.");
                bookings.change(user,pnr,path.equals("/restore"));
                redirect(req,res,"/ticket?pnr="+pnr);
            }
            case "/admin/manage" -> {
                Entity entity = entity(req);
                Integer id = Objects.toString(req.getParameter("id"), "").isBlank() ? null : positive(req,"id");
                var data = new LinkedHashMap<String,String>();
                for (var field : entity.getFields()) {
                    String value = req.getParameter(field.key());
                    data.put(field.key(), value == null ? null : value.strip());
                }
                admin.save(entity,id,"delete".equals(req.getParameter("action")),data);
                redirect(req,res,"/admin/manage?entity="+entity.getKey());
            }
            default -> res.sendError(404);
        }
    }

    private void verifyRegistration(String path, HttpServletRequest req, HttpServletResponse res)
            throws IOException, ServletException, SQLException {
        HttpSession session = req.getSession();
        synchronized (session) {
            var pending = (Pending) session.getAttribute(PENDING_REGISTRATION);
            if (pending == null) {
                redirect(req,res,"/register");
                return;
            }
            Instant now = Instant.now();
            if ("/verify/resend".equals(path)) {
                if (!pending.canResend(now) || !verification.allowSend(req.getRemoteAddr(),pending.email(),now)) {
                    verificationPage(req,res,pending,"Please wait before requesting another code.",429);
                } else if (sendCode(req,res,pending)) {
                    redirect(req,res,"/verify");
                }
                return;
            }

            String error = pending.check(req.getParameter("code"),now);
            if (error != null) {
                verificationPage(req,res,pending,error,400);
                return;
            }
            try {
                users.createVerifiedPassenger(pending.name(),pending.email(),pending.passwordHash());
            } catch (SQLException e) {
                if (e.getErrorCode() != 1062) throw e;
                session.removeAttribute(PENDING_REGISTRATION);
                problem(req,res,409,"This email is already registered. Sign in with the existing account.");
                return;
            }
            session.removeAttribute(PENDING_REGISTRATION);
            redirect(req,res,"/login");
        }
    }

    private boolean sendCode(HttpServletRequest req,HttpServletResponse res,Pending pending)
            throws ServletException,IOException {
        String code = verification.newCode();
        try {
            delivery.send(pending.email(),code);
            pending.issue(code,Instant.now());
            return true;
        } catch (IOException e) {
            log("Registration code delivery failed",e);
            problem(req,res,503,"The verification code could not be delivered. Try again later.");
            return false;
        }
    }

    private void verificationPage(HttpServletRequest req,HttpServletResponse res,Pending pending,String message,int status)
            throws ServletException,IOException {
        req.setAttribute("pendingEmail",pending.email());
        req.setAttribute("otpDemo",delivery.demoMode());
        req.setAttribute("verificationMessage",message);
        res.setStatus(status);
        view(req,res,"verify");
    }

    private Entity entity(HttpServletRequest req) {
        try { return Entity.valueOf(required(req,"entity",20).toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Choose a management section."); }
    }

    private String required(HttpServletRequest req,String key,int max) {
        String value = req.getParameter(key);
        if (value == null || value.isBlank() || value.strip().length()>max)
            throw new IllegalArgumentException("Check the " + key + " field.");
        return value.strip();
    }

    private String password(HttpServletRequest req) {
        String password = req.getParameter("password");
        if (password == null || password.isEmpty() || password.length()>128)
            throw new IllegalArgumentException("Check the password field.");
        return password;
    }

    private int positive(HttpServletRequest req,String key) {
        int value = Integer.parseInt(required(req,key,10));
        if (value<=0) throw new IllegalArgumentException("Choose a valid " + key + ".");
        return value;
    }

    private String email(HttpServletRequest req) {
        String email = required(req,"email",100).toLowerCase(Locale.ROOT);
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("Enter a valid email.");
        return email;
    }

    private void problem(HttpServletRequest req,HttpServletResponse res,int status,String message)
            throws ServletException,IOException {
        res.setStatus(status);
        req.setAttribute("message",message);
        view(req,res,"problem");
    }

    private void view(HttpServletRequest req,HttpServletResponse res,String page) throws ServletException,IOException {
        req.getRequestDispatcher("/WEB-INF/views/"+page+".jsp").forward(req,res);
    }

    private void redirect(HttpServletRequest req,HttpServletResponse res,String path) {
        res.setStatus(303);
        res.setHeader("Location",req.getContextPath()+"/app"+path);
    }
}
