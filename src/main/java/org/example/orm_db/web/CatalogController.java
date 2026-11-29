package org.example.orm_db.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.orm_db.entity.Category;
import org.example.orm_db.entity.Role;
import org.example.orm_db.entity.User;
import org.example.orm_db.repository.CategoryRepository;
import org.example.orm_db.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class CatalogController {
    private final UserRepository users;
    private final CategoryRepository categories;

    CatalogController(UserRepository users, CategoryRepository categories) {
        this.users = users;
        this.categories = categories;
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse createUser(@Valid @RequestBody UserRequest request) {
        return new IdResponse(users.save(new User(request.name(), request.email(), request.role())).getId());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    IdResponse createCategory(@Valid @RequestBody CategoryRequest request) {
        return new IdResponse(categories.save(new Category(request.name())).getId());
    }

    record UserRequest(@NotBlank @Size(max = 255) String name, @NotBlank @Email @Size(max = 255) String email,
                       @NotNull Role role) {
    }

    record CategoryRequest(@NotBlank @Size(max = 255) String name) {
    }
}
