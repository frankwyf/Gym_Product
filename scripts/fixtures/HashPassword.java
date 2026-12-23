import org.springframework.security.crypto.bcrypt.BCrypt;
class HashPassword {
    public static void main(String[] args) {
        System.out.print(BCrypt.hashpw(System.getenv("N0_FIXTURE_PASSWORD"), BCrypt.gensalt(10)));
    }
}
