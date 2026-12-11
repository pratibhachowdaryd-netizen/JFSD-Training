# Employee Management System — Spring Boot

This project was extracted from the uploaded Employee Management Spring Boot guide.

## Technology
- Java 21
- Spring Boot 3.5.7
- Maven
- Spring Web
- Jakarta Validation
- Swagger UI / OpenAPI
- In-memory `ArrayList` storage (no database)

## Open in VS Code
1. Extract the ZIP file.
2. Open VS Code.
3. Select **File → Open Folder**.
4. Select the extracted `employee-management` folder.
5. Open **Terminal → New Terminal**.

## Check Java and Maven
```powershell
java -version
mvn -version
```
The guide specifies Java 21.

## Run the project
Run these commands from the folder containing `pom.xml`:
```powershell
mvn clean install
mvn spring-boot:run
```

When the application starts, open:
http://localhost:8080/swagger-ui/index.html

## API endpoints
Base URL: `/api/employees`

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/employees` | Register an employee |
| GET | `/api/employees` | Get all employees |
| GET | `/api/employees/{id}` | Get employee by ID |
| PUT | `/api/employees/{id}` | Update an employee |
| DELETE | `/api/employees/{id}` | Delete an employee |
| GET | `/api/employees/department/{department}` | Filter by department |
| GET | `/api/employees/type/{type}` | Filter by employment type |

## Important
This learning project stores employee records in an `ArrayList`. It does not use MySQL, MongoDB, or another database. Records are cleared when the application stops.

The uploaded guide's example validation rules and API test cases are documented in the guide itself. Use Swagger UI to test the endpoints.
