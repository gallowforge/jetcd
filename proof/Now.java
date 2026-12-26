public class Now {
    public static void main(String[] args) {
        System.out.println(java.time.Instant.now() + " (java " + System.getProperty("java.version") + ")");
    }
}
