# CityPulse Backend

Backend service for **CityPulse**, an AI-assisted urban incident reporting, triage, and resolution platform.

Built with **Java 17, Spring Boot, PostgreSQL, and PostGIS**, the backend handles authentication, incident management, AI integration, workflow management, assignments, analytics, and audit tracking.

## 🔗 Links

- 🌐 **Website:** https://citypulse-frontend.netlify.app/
- ⚙️ **Backend API:** https://citypulse-backend-jy2v.onrender.com
- 🤖 **AI Service:** https://citypulse-ml.onrender.com

## 🛠️ Tech Stack

- Java 17
- Spring Boot 3.3.2
- Spring Data JPA / Hibernate
- PostgreSQL + PostGIS
- Flyway
- JWT Authentication
- Maven
- REST APIs
- Hibernate Spatial

## 🏗️ Architecture

```text
React Frontend
      │
      │ REST API
      ▼
Spring Boot Backend
      │
 ┌────┴─────┐
 ▼          ▼
PostgreSQL  FastAPI
+ PostGIS   AI Service
