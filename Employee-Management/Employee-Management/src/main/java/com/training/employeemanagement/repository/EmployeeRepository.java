
package com.training.employeemanagement.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.training.employeemanagement.model.Employee;

public interface EmployeeRepository extends MongoRepository<Employee, String> {
}

