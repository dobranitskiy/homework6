package com.homework;

import com.homework.csv.CsvParser;
import com.homework.model.*;

import java.util.List;

public class Main {

    public static void main(String[] args) {
        CsvParser parser = new CsvParser();

        List<Person> people = List.of(
                person(1, "Ivan Ivanov", 25),
                person(2, "Maria Petrova", 30)
        );
        parser.saveToCsv("people.csv", people, Person.class);
        parser.saveToCsv("people.csv.gz", people, Person.class);
        parser.saveToCsv("people.zip", people, Person.class);

        System.out.println("=== Person from CSV ===");
        parser.parseFromCsv("people.csv", Person.class).forEach(System.out::println);

        System.out.println("=== Person from GZIP ===");
        parser.parseFromCsv("people.csv.gz", Person.class).forEach(System.out::println);

        System.out.println("=== Person from ZIP ===");
        parser.parseFromCsv("people.zip", Person.class).forEach(System.out::println);

        List<Employee> employees = List.of(
                employee(1, "Ivan Ivanov", "Lenina 10", 42),
                employee(2, "Maria Petrova", "Pushkina 5", 7)
        );
        parser.saveToCsv("employees.csv", employees, Employee.class);

        System.out.println("\n=== Employee from CSV (nested Address) ===");
        parser.parseFromCsv("employees.csv", Employee.class).forEach(System.out::println);

        List<Course> courses = List.of(
                course("Java Basics",  List.of("oop", "collections", "streams"), List.of("Gandalf", "Frodo")),
                course("Spring Basics", List.of("spring", "boot", "web"),        List.of("Arathorn", "Legolas"))
        );
        parser.saveToCsv("courses.csv", courses, Course.class);

        System.out.println("\n=== Course from CSV (List fields) ===");
        parser.parseFromCsv("courses.csv", Course.class).forEach(System.out::println);
    }

    private static Person person(int id, String name, int age) {
        Person p = new Person();
        p.setId(id); p.setName(name); p.setAge(age);
        return p;
    }

    private static Employee employee(int id, String name, String street, int flat) {
        Employee e = new Employee();
        e.setId(id); e.setName(name);
        Address a = new Address();
        a.setStreet(street); a.setFlat(flat);
        e.setAddress(a);
        return e;
    }

    private static Course course(String name, java.util.List<String> tags, java.util.List<String> authors) {
        Course c = new Course();
        c.setName(name); c.setTags(tags); c.setAuthors(authors);
        return c;
    }
}
