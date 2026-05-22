# Scheduler Core Library

An advanced, pure-Java **Backtracking Scheduling Engine** designed for educational and aviation ERP systems. This library isolates the complex mathematics of school scheduling from your database layers, making it highly reusable, testable, and robust.

---

## Key Features

- **Backtracking CSP (Constraint Satisfaction Problem) Solver:** Explores the search space to find valid chronological schedules, backtracks when resource deadlocks occur, and avoids half-completed gaps.
- **MRV (Minimum Remaining Values) Priority Heuristic:** Prioritizes scheduling subjects with the highest remaining hour requirements first, maximizing solver success.
- **Fair Resource Load Balancing:** Shuffles and rotates eligible instructors to evenly distribute the teaching workload.
- **Dynamic Adaptability via Bridges:** Uses simple domain-agnostic interfaces, allowing any host application to bridge its custom JPA database entities directly to the solver.
- **Timeout & Best-Effort Fallbacks:** Ensures zero production crashes by stopping search and returning the best partial schedule found so far if the constraint space takes too long to solve (5-second threshold).

---

## Module Directory Structure

```text
scheduler-library/
├── pom.xml
├── README.md
└── src/
    └── main/
        └── java/
            └── shaz/
                └── scheduler/
                    └── core/
                        ├── interfaces/
                        │   ├── SchedulableSubject.java
                        │   ├── SchedulableInstructor.java
                        │   ├── SchedulableClassroom.java
                        │   ├── TimeSlotTemplate.java
                        │   └── ResourceAvailabilityProvider.java
                        ├── model/
                        │   ├── ScheduleResult.java
                        │   ├── SchedulingRequest.java
                        │   └── SchedulingResponse.java
                        └── solver/
                            └── BacktrackingScheduler.java
```

---

## Publishing to GitHub Packages

To publish this library to your private or public GitHub Packages registry so you can import it in any project:

### 1. Update `pom.xml`
In `pom.xml`, replace the `distributionManagement` section's URLs with your GitHub organization/repository info:

```xml
<distributionManagement>
    <repository>
        <id>github</id>
        <name>GitHub Packages</name>
        <url>https://maven.pkg.github.com/YOUR_GITHUB_USERNAME/YOUR_REPOSITORY_NAME</url>
    </repository>
</distributionManagement>
```

### 2. Configure your Maven `settings.xml`
Ensure your local `~/.m2/settings.xml` contains your GitHub Personal Access Token (PAT) with package write permissions:

```xml
<settings>
    <servers>
        <server>
            <id>github</id>
            <username>YOUR_GITHUB_USERNAME</username>
            <password>YOUR_GITHUB_PERSONAL_ACCESS_TOKEN</password>
        </server>
    </servers>
</settings>
```

### 3. Deploy
Run the deploy command from the `scheduler-library` directory:
```bash
mvn clean deploy
```

---

## How to Integrate it in Your Spring Boot ERP Backend

Once published, you can pull this library as a dependency in your main `erp-backend`:

```xml
<dependency>
    <groupId>shaz.scheduler</groupId>
    <artifactId>scheduler-core</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Step 1: Bridge Your Database Entities
Simply let your existing database-backed JPA entities implement the library's interfaces.

#### **Classroom Entity Bridge:**
```java
@Entity
@Table(name = "classrooms")
public class ClassroomEntity implements SchedulableClassroom {
    
    @Id @GeneratedValue
    private Long classroomId;
    private String name;
    private int capacity;

    @Override
    public Long getClassroomId() { return this.classroomId; }
    
    @Override
    public String getClassroomName() { return this.name; }
    
    @Override
    public int getCapacity() { return this.capacity; }
}
```

#### **Subject Entity Bridge:**
```java
@Entity
public class SubjectEntity implements SchedulableSubject {
    @Id
    private Long id;
    private String name;
    
    @Transient // Handled dynamically in service layer
    private long remainingMinutes;

    @Override
    public Long getSubjectId() { return this.id; }
    @Override
    public String getSubjectName() { return this.name; }
    @Override
    public long getRemainingMinutes() { return this.remainingMinutes; }
    
    public void setRemainingMinutes(long remainingMinutes) { this.remainingMinutes = remainingMinutes; }
}
```

---

### Step 2: Implement the Availability Provider
In your Spring service layer, implement `ResourceAvailabilityProvider` to run database queries checks.

```java
@Service
@RequiredArgsConstructor
public class DatabaseAvailabilityProvider implements ResourceAvailabilityProvider {

    private final CentralizedScheduleRepository scheduleRepository;

    @Override
    public boolean isInstructorAvailable(Long instructorId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        // Query database to see if this instructor has any other scheduled events overlapping this slot
        return !scheduleRepository.existsByInstructorIdAndDateAndOverlap(instructorId, date, startTime, endTime);
    }

    @Override
    public boolean isClassroomAvailable(Long classroomId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        // Query database to see if this classroom has any other classes overlapping this slot
        return !scheduleRepository.existsByClassroomIdAndDateAndOverlap(classroomId, date, startTime, endTime);
    }
}
```

---

### Step 3: Run the Scheduler
Invoke the solver directly in your Spring Boot controller or service layer:

```java
@Service
@RequiredArgsConstructor
public class GroundSchedulingService {

    private final DatabaseAvailabilityProvider availabilityProvider;

    public SchedulingResponse runAutoSchedule(AutoScheduleRequest request) {
        // 1. Fetch data from Spring JPA repositories
        List<SchedulableSubject> subjects = getSubjectsWithRemainingMinutes(request.getBatchId());
        List<SchedulableInstructor> instructors = getQualifiedInstructorsForBatch(request.getBatchId());
        List<SchedulableClassroom> classrooms = classroomRepository.findAll();
        
        // 2. Build the request payload
        SchedulingRequest schedulingRequest = new SchedulingRequest(
                request.getBatchStrength(),
                request.getWorkingDates(),
                request.getTimeSlots(),
                subjects,
                instructors,
                classrooms,
                availabilityProvider
        );

        // 3. Solve!
        BacktrackingScheduler scheduler = new BacktrackingScheduler();
        SchedulingResponse response = scheduler.solve(schedulingRequest);

        // 4. Save results back to your database
        if (response.isSuccess()) {
            saveSchedulesToDatabase(response.getSchedules(), request.getBatchId());
        }

        return response;
    }
}
```
