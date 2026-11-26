package in.railease.model;

public record User(int id, String name, String role) {
    public boolean admin() { return "ADMIN".equals(role); }
}
