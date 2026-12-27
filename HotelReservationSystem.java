import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class HotelReservationSystem {

    // ==========================================
    // 1. DATABASE (ENTITIES) LAYER - CHAPTER 3
    // ==========================================
    static class User {
        String userID, fullName, email, password, role;
        User(String userID, String fullName, String email, String password, String role) {
            this.userID = userID; this.fullName = fullName;
            this.email = email; this.password = password; this.role = role;
        }
    }

    static class Room {
        String roomID, roomNumber, roomType, status;
        double pricePerNight;
        Room(String roomID, String roomNumber, String roomType, double pricePerNight, String status) {
            this.roomID = roomID; this.roomNumber = roomNumber;
            this.roomType = roomType; this.pricePerNight = pricePerNight; this.status = status;
        }
    }

    static class Reservation {
        String reservationID, userID, guestName, roomID, roomInfo, checkInDate, checkOutDate, status, transactionRef;
        double totalCost;
        Reservation(String reservationID, String userID, String guestName, String roomID, String roomInfo,
                    String checkInDate, String checkOutDate, double totalCost, String status, String transactionRef) {
            this.reservationID = reservationID; this.userID = userID; this.guestName = guestName;
            this.roomID = roomID; this.roomInfo = roomInfo; this.checkInDate = checkInDate;
            this.checkOutDate = checkOutDate; this.totalCost = totalCost;
            this.status = status; this.transactionRef = transactionRef;
        }
    }

    // In-Memory Data Store
    static List<User> users = new ArrayList<>();
    static List<Room> rooms = new ArrayList<>();
    static List<Reservation> reservations = new ArrayList<>();
    static Map<String, User> sessions = new HashMap<>();

    static void seedData() {
        users.add(new User("U-101", "Ahmed Al-Masri", "guest@hotel.com", "123456", "Guest"));
        users.add(new User("U-102", "Sara Reception", "reception@hotel.com", "123456", "Receptionist"));
        users.add(new User("U-103", "Dr. Manager", "manager@hotel.com", "123456", "Manager"));

        rooms.add(new Room("R-101", "101", "Single", 80.0, "Available"));
        rooms.add(new Room("R-102", "102", "Double", 130.0, "Available"));
        rooms.add(new Room("R-201", "201", "Suite", 250.0, "Available"));
        rooms.add(new Room("R-202", "202", "Double", 130.0, "Available"));
    }

    // ==========================================
    // 2. CONTROLS LAYER - CHAPTER 3
    // ==========================================
    static class AuthControl {
        static User verifyUser(String email, String password) {
            for (User u : users) {
                if (u.email.equalsIgnoreCase(email) && u.password.equals(password)) {
                    return u;
                }
            }
            return null;
        }
    }

    static class RoomControl {
        static List<Room> searchAvailableRooms() {
            List<Room> available = new ArrayList<>();
            for (Room r : rooms) {
                if ("Available".equals(r.status)) available.add(r);
            }
            return available;
        }

        static void saveRoomDetails(String roomNumber, String roomType, double price) {
            for (Room r : rooms) {
                if (r.roomNumber.equals(roomNumber)) {
                    r.roomType = roomType;
                    r.pricePerNight = price;
                    return;
                }
            }
            String id = "R-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
            rooms.add(new Room(id, roomNumber, roomType, price, "Available"));
        }
    }

    static class BookingControl {
        static String createBooking(User user, String roomID, String checkIn, String checkOut, String cardNumber) {
            Room targetRoom = null;
            for (Room r : rooms) {
                if (r.roomID.equals(roomID)) { targetRoom = r; break; }
            }
            if (targetRoom == null || !"Available".equals(targetRoom.status)) {
                return "ERR:Room is no longer available.";
            }

            long nights = ChronoUnit.DAYS.between(LocalDate.parse(checkIn), LocalDate.parse(checkOut));
            if (nights <= 0) {
                return "ERR:Check-out date must be after check-in date.";
            }
            if (cardNumber == null || cardNumber.trim().length() < 8) {
                return "ERR:Payment Declined - Invalid card details.";
            }

            double totalCost = nights * targetRoom.pricePerNight;
            String resID = "RES-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            String txRef = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String roomInfo = "#" + targetRoom.roomNumber + " (" + targetRoom.roomType + ")";

            reservations.add(new Reservation(resID, user.userID, user.fullName, targetRoom.roomID,
                    roomInfo, checkIn, checkOut, totalCost, "Confirmed", txRef));
            targetRoom.status = "Booked";

            return "OK:Booking Confirmed! ID: " + resID + " | Nights: " + nights +
                   " | Total Paid: $" + totalCost + " | Payment Ref: " + txRef;
        }

        static boolean cancelReservation(String resID) {
            for (Reservation res : reservations) {
                if (res.reservationID.equals(resID) && "Confirmed".equals(res.status)) {
                    res.status = "Cancelled";
                    for (Room r : rooms) {
                        if (r.roomID.equals(res.roomID)) r.status = "Available";
                    }
                    return true;
                }
            }
            return false;
        }
    }

    static class ReportControl {
        static int getTotalRooms() { return rooms.size(); }
        static int getBookedRooms() {
            int count = 0;
            for (Room r : rooms) if (!"Available".equals(r.status)) count++;
            return count;
        }
        static double getOccupancyRate() {
            return rooms.isEmpty() ? 0.0 : Math.round((getBookedRooms() * 1000.0 / rooms.size())) / 10.0;
        }
        static double getTotalRevenue() {
            double sum = 0;
            for (Reservation res : reservations) {
                if (!"Cancelled".equals(res.status)) sum += res.totalCost;
            }
            return sum;
        }
    }
    // ==========================================
    // 3. INTERFACE (BOUNDARY) LAYER - HTTP SERVER
    // ==========================================
    static String tag(String tagName, String content, String... attrs) {
        StringBuilder sb = new StringBuilder();
        sb.append((char) 60).append(tagName);
        for (int i = 0; i < attrs.length - 1; i += 2) {
            sb.append(" ").append(attrs[i]).append("=\"").append(attrs[i + 1]).append("\"");
        }
        sb.append((char) 62);
        if (tagName.equals("input") || tagName.equals("meta") || tagName.equals("br")) {
            return sb.toString();
        }
        sb.append(content).append((char) 60).append("/").append(tagName).append((char) 62);
        return sb.toString();
    }

    static String renderLayout(String title, String bodyHtml, User user) {
        String css =
            "body { font-family: 'Segoe UI', Arial, sans-serif; background: #f1f5f9; margin: 0; color: #0f172a; }" +
            ".nav { background: #1e3a8a; color: white; padding: 14px 30px; display: flex; justify-content: space-between; align-items: center; }" +
            ".nav a { color: white; text-decoration: none; margin-left: 15px; padding: 6px 12px; border-radius: 5px; background: #2563eb; }" +
            ".nav a.btn-danger { background: #dc2626; }" +
            ".container { max-width: 1000px; margin: 30px auto; background: white; padding: 25px; border-radius: 10px; box-shadow: 0 2px 10px rgba(0,0,0,0.08); }" +
            "h2, h3 { color: #1e3a8a; border-bottom: 2px solid #e2e8f0; padding-bottom: 8px; }" +
            ".grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 15px; margin: 15px 0; }" +
            ".card { border: 1px solid #cbd5e1; border-radius: 8px; padding: 15px; background: #f8fafc; }" +
            ".stat { background: #e0f2fe; border-left: 4px solid #0284c7; padding: 15px; border-radius: 6px; }" +
            "input, select { width: 100%; padding: 9px; margin: 6px 0 12px 0; border: 1px solid #cbd5e1; border-radius: 5px; box-sizing: border-box; }" +
            "button { background: #0284c7; color: white; border: none; padding: 10px 16px; border-radius: 5px; cursor: pointer; font-weight: bold; }" +
            "button:hover { background: #0369a1; }" +
            ".btn-cancel { background: #dc2626; padding: 6px 10px; font-size: 13px; }" +
            "table { width: 100%; border-collapse: collapse; margin-top: 15px; }" +
            "th, td { border: 1px solid #cbd5e1; padding: 10px; text-align: left; }" +
            "th { background: #e0f2fe; color: #0f172a; }" +
            ".alert { padding: 12px; border-radius: 6px; margin-bottom: 15px; }" +
            ".alert-success { background: #dcfce7; color: #166534; border: 1px solid #86efac; }" +
            ".alert-error { background: #fee2e2; color: #991b1b; border: 1px solid #fca5a5; }";

        String nav = "";
        if (user != null) {
            String left = tag("strong", "Hotel Reservation System") + " | Welcome, " + user.fullName + " (" + user.role + ")";
            String right = tag("a", "Dashboard", "href", "/dashboard") + tag("a", "Logout", "href", "/logout", "class", "btn-danger");
            nav = tag("div", tag("div", left) + tag("div", right), "class", "nav");
        }

        String head = tag("head", tag("meta", "", "charset", "UTF-8") + tag("title", title) + tag("style", css));
        String body = tag("body", nav + tag("div", bodyHtml, "class", "container"));
        return tag("html", head + body, "lang", "en");
    }

    static String renderLoginPage(String errorMsg) {
        String alert = errorMsg.isEmpty() ? "" : tag("div", errorMsg, "class", "alert alert-error");
        String info = tag("p", "Demo Accounts (Password for all: " + tag("strong", "123456") + "):");
        String accounts = tag("ul",
            tag("li", tag("strong", "Guest: ") + "guest@hotel.com") +
            tag("li", tag("strong", "Receptionist: ") + "reception@hotel.com") +
            tag("li", tag("strong", "Manager: ") + "manager@hotel.com")
        );
        String form = tag("form",
            tag("label", "Email Address:") +
            tag("input", "", "type", "email", "name", "email", "value", "guest@hotel.com", "required", "required") +
            tag("label", "Password:") +
            tag("input", "", "type", "password", "name", "password", "value", "123456", "required", "required") +
            tag("button", "Login to System", "type", "submit"),
            "method", "POST", "action", "/login"
        );
        String body = alert + tag("h2", "Hotel Reservation System — LoginScreen (Java SE)") + info + accounts + form;
        return renderLayout("Login - Hotel Reservation System", body, null);
    }

    static String renderDashboardPage(User user, String msg, boolean isError) {
        String alert = msg.isEmpty() ? "" : tag("div", msg, "class", isError ? "alert alert-error" : "alert alert-success");

        StringBuilder roomCards = new StringBuilder();
        for (Room r : RoomControl.searchAvailableRooms()) {
            String form = tag("form",
                tag("input", "", "type", "hidden", "name", "room_id", "value", r.roomID) +
                tag("label", "Check-in Date:") +
                tag("input", "", "type", "date", "name", "check_in", "value", "2026-12-25", "required", "required") +
                tag("label", "Check-out Date:") +
                tag("input", "", "type", "date", "name", "check_out", "value", "2026-12-28", "required", "required") +
                tag("label", "Card Number (Payment System):") +
                tag("input", "", "type", "text", "name", "card_number", "value", "4532-1100-8899-2211", "required", "required") +
                tag("button", "Book & Pay Now", "type", "submit"),
                "method", "POST", "action", "/book"
            );
            String cardContent =
                tag("h3", "Room #" + r.roomNumber + " — " + r.roomType) +
                tag("p", "Price: " + tag("strong", "$" + r.pricePerNight + "/night")) +
                tag("p", "Status: " + tag("strong", r.status, "style", "color:green;")) +
                form;
            roomCards.append(tag("div", cardContent, "class", "card"));
        }

        StringBuilder resRows = new StringBuilder();
        for (Reservation res : reservations) {
            String cancelBtn = "";
            if ("Confirmed".equals(res.status)) {
                cancelBtn = tag("form",
                    tag("input", "", "type", "hidden", "name", "res_id", "value", res.reservationID) +
                    tag("button", "Cancel", "type", "submit", "class", "btn-cancel"),
                    "method", "POST", "action", "/cancel", "style", "margin:0;"
                );
            }
            String cells =
                tag("td", res.reservationID) +
                tag("td", res.guestName) +
                tag("td", res.roomInfo) +
                tag("td", res.checkInDate + " to " + res.checkOutDate) +
                tag("td", "$" + res.totalCost) +
                tag("td", tag("strong", res.status)) +
                tag("td", cancelBtn);
            resRows.append(tag("tr", cells));
        }

        String managerSection = "";
        if ("Manager".equals(user.role)) {
            String stats = tag("div",
                tag("div", tag("strong", "Total Rooms: ") + ReportControl.getTotalRooms(), "class", "stat") +
                tag("div", tag("strong", "Booked Rooms: ") + ReportControl.getBookedRooms(), "class", "stat") +
                tag("div", tag("strong", "Occupancy Rate: ") + ReportControl.getOccupancyRate() + "%", "class", "stat") +
                tag("div", tag("strong", "Total Revenue: ") + "$" + ReportControl.getTotalRevenue(), "class", "stat"),
                "class", "grid"
            );
            String addForm = tag("form",
                tag("label", "Room Number:") +
                tag("input", "", "type", "text", "name", "room_number", "placeholder", "e.g. 305", "required", "required") +
                tag("label", "Room Type:") +
                tag("select",
                    tag("option", "Single", "value", "Single") +
                    tag("option", "Double", "value", "Double") +
                    tag("option", "Suite", "value", "Suite"),
                    "name", "room_type"
                ) +
                tag("label", "Price Per Night ($):") +
                tag("input", "", "type", "number", "name", "price", "value", "150", "required", "required") +
                tag("button", "Add / Update Room", "type", "submit"),
                "method", "POST", "action", "/add_room", "class", "card"
            );
            managerSection =
                tag("h2", "AdminDashboard — Analytical Reports (ReportControl)") + stats +
                tag("h2", "Manage Rooms & Prices (RoomControl)") + addForm;
        }

        String roomsGrid = tag("div", roomCards.length() > 0 ? roomCards.toString() : "No available rooms.", "class", "grid");
        String tableHead = tag("tr",
            tag("th", "Res ID") + tag("th", "Guest") + tag("th", "Room") +
            tag("th", "Dates") + tag("th", "Total") + tag("th", "Status") + tag("th", "Action")
        );
        String tableBody = resRows.length() > 0 ? resRows.toString() : tag("tr", tag("td", "No reservations yet.", "colspan", "7"));
        String resTable = tag("table", tableHead + tableBody);

        String body = alert + managerSection +
            tag("h2", "Search Available Rooms & Book Room (SearchScreen & BookingScreen)") + roomsGrid +
            tag("h2", "Reservations List & Cancellation (BookingControl)") + resTable;
        return renderLayout("Dashboard - Hotel Reservation System", body, user);
    }

    static class MainHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            User user = getCurrentUser(ex);

            if ("/logout".equals(path)) {
                ex.getResponseHeaders().add("Set-Cookie", "session_id=; Max-Age=0; Path=/");
                redirect(ex, "/");
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                String rawBody = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                Map<String, String> params = parseForm(rawBody);

                if ("/login".equals(path)) {
                    User auth = AuthControl.verifyUser(params.get("email"), params.get("password"));
                    if (auth != null) {
                        String sid = UUID.randomUUID().toString();
                        sessions.put(sid, auth);
                        ex.getResponseHeaders().add("Set-Cookie", "session_id=" + sid + "; Path=/");
                        redirect(ex, "/dashboard");
                    } else {
                        sendHtml(ex, renderLoginPage("Invalid email or password!"));
                    }
                    return;
                }

                if (user == null) {
                    redirect(ex, "/");
                    return;
                }

                if ("/book".equals(path)) {
                    String res = BookingControl.createBooking(user, params.get("room_id"),
                            params.get("check_in"), params.get("check_out"), params.get("card_number"));
                    if (res.startsWith("ERR:")) {
                        sendHtml(ex, renderDashboardPage(user, res.substring(4), true));
                    } else {
                        sendHtml(ex, renderDashboardPage(user, res.substring(3), false));
                    }
                    return;
                }

                if ("/cancel".equals(path)) {
                    boolean ok = BookingControl.cancelReservation(params.get("res_id"));
                    sendHtml(ex, renderDashboardPage(user,
                            ok ? "Reservation cancelled and room restored to Available." : "Unable to cancel.", !ok));
                    return;
                }

                if ("/add_room".equals(path)) {
                    RoomControl.saveRoomDetails(params.get("room_number"), params.get("room_type"),
                            Double.parseDouble(params.get("price")));
                    sendHtml(ex, renderDashboardPage(user, "Room #" + params.get("room_number") + " saved successfully!", false));
                    return;
                }
            }

            if (user == null) {
                sendHtml(ex, renderLoginPage(""));
            } else {
                sendHtml(ex, renderDashboardPage(user, "", false));
            }
        }
    }

    static User getCurrentUser(HttpExchange ex) {
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String c : cookies) {
            for (String part : c.split(";")) {
                if (part.trim().startsWith("session_id=")) {
                    return sessions.get(part.trim().substring(11));
                }
            }
        }
        return null;
    }

    static Map<String, String> parseForm(String raw) {
        Map<String, String> map = new HashMap<>();
        for (String pair : raw.split("&")) {
            List<String> kv = Arrays.asList(pair.split("=", 2));
            if (kv.size() == 2) {
                map.put(URLDecoder.decode(kv.get(0), StandardCharsets.UTF_8),
                        URLDecoder.decode(kv.get(1), StandardCharsets.UTF_8));
            }
        }
        return map;
    }

    static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().add("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    static void sendHtml(HttpExchange ex, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    public static void main(String... args) throws IOException {
        seedData();
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", new MainHandler());
        server.setExecutor(null);
        System.out.println("====================================================");
        System.out.println("Java Hotel Reservation System running at: http://localhost:8080");
        System.out.println("====================================================");
        server.start();
    }
}
