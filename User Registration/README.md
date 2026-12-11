# Spring Boot User Registration API

## Open in VS Code
1. Extract this ZIP.
2. Open the `user-registration-vscode` folder in VS Code (the folder containing `pom.xml`).
3. Install the VS Code Extension Pack for Java and Spring Boot Extension Pack.
4. Use JDK 21.
5. Open Terminal > New Terminal.

## Check Java and Maven
```bash
java -version
mvn -version
```

## Build
```bash
mvn clean install
```

## Run
```bash
mvn spring-boot:run
```

The API runs at http://localhost:8080.

## Swagger UI
Open http://localhost:8080/swagger-ui/index.html

## API endpoints
- POST   /api/users/register
- GET    /api/users
- GET    /api/users/{id}
- PUT    /api/users/{id}
- DELETE /api/users/{id}

## Important
This version stores users in an in-memory ArrayList. Data is lost when the application stops.
Passwords are stored as BCrypt hashes and are not included in API responses.
