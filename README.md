# Social Media Management Platform

**AI-Powered Social Media Management for Modern Creators**

[![License: BSL](https://img.shields.io/badge/License-BSL-0630F0.svg)](https://mariadb.com/bsl11/)
[![Java](https://img.shields.io/badge/Java-21+-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5+-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18+-61DAFB.svg)](https://reactjs.org/)

---

## Overview

A comprehensive social media management platform that helps creators, marketers, and businesses manage their social media presence across multiple platforms. Built with microservices architecture, it offers intelligent scheduling, cross-platform publishing, real-time analytics, and AI-powered features.

### Why Use This Platform?

- 🤖 **AI-Powered**: Optimal posting times, hashtag suggestions, and content variations
- 📱 **Multi-Platform**: LinkedIn, Twitter, Instagram, Facebook, TikTok support
- 📊 **Analytics**: Real-time metrics and engagement tracking
- 🔔 **Smart Notifications**: Never miss important interactions
- 🎨 **Adaptive Composer**: Dynamic UI for each platform's unique features
- 🔒 **Secure**: OAuth2, encrypted tokens, GDPR-compliant

---

## Key Features

### Content Management
- Multi-platform post composer with live preview
- Platform-specific fields (LinkedIn PDFs, Twitter threads, Instagram carousels)
- Media library with image, video, and document support
- Draft management and versioning

### Intelligent Scheduling
- Timezone-aware scheduling
- Visual content calendar
- Queue management with retry logic
- Bulk scheduling support

### Multi-Platform Publishing
- **LinkedIn**: Posts, articles, PDFs, videos
- **Twitter/X**: Tweets, threads, polls, media
- **Instagram**: Posts, reels, carousels, stories
- **Facebook**: Posts, photos, videos, events

### Analytics & Insights
- Real-time engagement metrics (likes, comments, shares)
- Platform-specific dashboards
- Trend analysis and reporting
- Data export (CSV/PDF)

### AI Features
- **Best Posting Time**: ML-based engagement predictions
- **Hashtag Generator**: Context-aware suggestions
- **Content Variations**: Platform-optimized content
- **Smart Reminders**: Maintain posting consistency

### Notifications
- Multi-channel alerts (in-app, email, push)
- Smart notification rules
- Daily/weekly digests
- Deep linking to content

---

## Tech Stack

### Backend
- **Framework**: Spring Boot 3.5+, Java 21+
- **Database**: PostgreSQL 15+
- **Message Queue**: Apache Kafka
- **Job Scheduler**: Apache Kafka
- **Security**: Spring Security, OAuth2, JWT

### Frontend
- **Framework**: React 18+, TypeScript
- **UI**: Tailwind CSS, shadcn/ui
- **Charts**: Recharts
- **State**: Redux Toolkit / Zustand

### Infrastructure
- **Containers**: Docker, Docker Compose
- **Orchestration**: Kubernetes
- **CI/CD**: GitHub Actions, Jenkins
- **Monitoring**: Prometheus, Grafana
- **Tracing**: OpenTelemetry

---

## Services

| Service | Responsibility | Technology |
|---------|--------------------------------|------------|
| **API Gateway** | Routing, authentication | Spring Cloud Gateway |
| **User Service** | Profiles, preferences, settings, User authentication, OAuth2, JWT tokens | Spring Security |
| **Scheduler Service** | Job scheduling, timezone handling | Spring Boot |
| **Post Service** | Multi-platform publishing, retries | Spring Boot, Apache Kafka |
| **Social Account Service** | Manage multiple social accounts | Spring Kafka, Apache Kafka |
| **Analytics Service** |Suggests Best Time for Post | Spring Boot |
| **AI Service** | Best time, hashtags, variations | Spring Boot |
| **Notification Service** | Multi-channel notifications | Spring Boot, FCM |
| **Media Service** | Stores to media assets of file | Spring Boot, MINIO S3 |

---

## Getting Started

### Prerequisites

- Java 21+
- Node.js 22+
- Docker & Docker Compose
- Git

### Quick Start

```bash
# Clone the repository
git clone https://github.com/ZRishu/social-media-scheduler-backend.git
cd social-media-scheduler-backend

# Start infrastructure services (PostgreSQL, Redis)
docker-compose up -d

# Configure environment variables
change .env.example to .env
Set environment variables in services according to the requirements
# Edit .env with your social platform API keys

# Start frontend (new terminal)
cd frontend
npm install
npm run dev
```

### Access the Application

- **Web App**: http://localhost:3000
- **API Gateway**: http://localhost:8080
- **Swagger UI**: http://localhost:8080/swagger-ui.html

---

## API Documentation

Full API documentation is available via Swagger UI at:
```
http://localhost:8080/swagger-ui.html
```

## Testing and Benchmarks

Business-service unit tests use JUnit 5 and Mockito to exercise service behavior and dependency interactions without requiring live databases, Kafka, MinIO, or social-platform APIs. Run a module's full test suite from the repository root with Java 21:

```bash
./post-service/mvnw -f <module>/pom.xml test
```

| Module | New focused test cases |
|---|---:|
| API Gateway | 3 |
| Analytics | 6 |
| AI | 1 |
| Keycloak event listener | 3 |
| Media storage | 2 |
| Post | 4 |
| Scheduler | 4 |
| Social account | 5 |
| User | 4 |
| **Total added** | **32** |

These tests cover service implementations, event listeners, and API gateway filters; they are unit tests, not integration or load-test results. Results from this environment:

| Module | Result |
|---|---|
| Keycloak event listener | **3 passed** |
| API Gateway | Blocked before tests: `LoggingGlobalFilter`'s Lombok-generated `log` field is missing with the available Java 27 compiler. |
| Analytics | Blocked before tests: `spring-ai-core:1.0.0-M1` could not be resolved because the Spring repository host was unreachable. |
| AI, Post, Scheduler, Social account, User | Blocked before tests: compilation fails in the existing annotation-processing setup under Java 27 (`TypeTag :: UNKNOWN`). These modules target Java 21. |
| Media storage | Blocked before tests: compilation fails in the existing annotation-processing setup under Java 27 (`EndPosTable`). The suite was attempted after test runs were authorized. |

Use the supported Java 21 runtime and ensure Maven dependencies are reachable before treating the blocked suites as verified. Keycloak's Mockito suite is configured for Byte Buddy's experimental class-file support because the available Java 27 runtime is newer than the version officially supported by its bundled Byte Buddy.

Google Benchmark targets native C++ and is not applicable to this Java/Spring codebase. No Google Benchmark numbers are available or reported. For JVM performance measurements, use a JVM benchmark harness such as JMH and record the workload, JVM version, hardware, and measured throughput/latency; performance benchmarking has not been run for this project.

### Authentication

All requests require a JWT token:
```bash
Authorization: Bearer <your_jwt_token>
```

### Example Request

```bash
# Create a new post
curl -X POST http://localhost:8080/api/v1/content/posts \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "content": "Hello World!",
    "platforms": ["linkedin", "twitter"],
    "scheduledAt": "2025-11-01T14:00:00Z"
  }'
```

---

## Contributing

We welcome contributions! Here's how:

1. Fork the repository
2. Create a feature branch: `git checkout -b feature/amazing-feature`
3. Commit your changes: `git commit -m 'Add amazing feature'`
4. Push to the branch: `git push origin feature/amazing-feature`
5. Open a Pull Request

### Guidelines

- Follow existing code style
- Write tests for new features
- Update documentation as needed
- Keep commits atomic and descriptive

---

## License

This project is licensed under the BSL License - see the [LICENSE](LICENSE) file for details.

---
