# Starts the Spring Boot backend (http://localhost:8080). Run from the project root.
# Set your MySQL password first if it is not "root":  $env:DB_PASSWORD = "your-password"
if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = "root" }
mvn -pl backend spring-boot:run
