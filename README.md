# Decentralized IoT-Based Camera System

## Project Overview
The Decentralized IoT-Based Camera System is a comprehensive, blockchain-backed video integrity verification platform with ML-powered security and vulnerability detection. It ensures tamper-proof storage of CCTV metadata and provides real-time integrity verification, defending against unauthorized access and malicious network activity.

## Key Features
- **Machine Learning Threat Detection:** Analyzes network flows from cameras to detect malicious traffic and assesses camera vulnerability based on historical Common Vulnerabilities and Exposures (CVEs).
- **Blockchain Integrity Validation:** Stores video metadata and immutable hashes on a decentralized blockchain network to prevent tampering and guarantee data integrity.
- **Backend & Connectivity Orchestration:** A robust backend architecture (Spring Boot) managing data flow, API requests, and database persistence.
- **Frontend Dashboard:** A user-friendly web interface to visualize blockchain nodes, view camera integrity status, and manage the system.
- **Edge Deployment:** Edge agent integration for signature-verified submissions directly from camera devices.

## System Components
The system consists of several interconnected modules working together to provide end-to-end security:
- **`dics_frontend` (Frontend UI)**: Web browser interface for real-time monitoring, verification, and control.
- **`dics_backend` (Spring Boot Backend)**: Core API layer, integrating the blockchain network and managing database records.
- **ML Engine**: LightGBM and scikit-learn models for classifying network flows and predicting camera vulnerabilities, served through a TensorFlow-Serving-compatible REST API.
- **`cctv-orchestrator`**: Manages edge agents, automated workflows, and interactions with the CCTV data streams.

---

## Contributions & Work Allocation

The success of this project is driven by the collaborative efforts of our team:

- **Jarvis Suvi** (@jarvis0626)
  **Role:** Machine Learning Engineer
  - Built the ML model that analyzes network flows from the CCTV cameras to identify and block malicious traffic.
  - Created the ML model that evaluates the security level of a camera based on previous CVEs (Common Vulnerabilities and Exposures).

- **Joel Inian F** (@JojoAArtI)
  **Role:** Blockchain Developer
  - Implemented the blockchain infrastructure of the project.
  - Ensured immutable hash storage, tamper detection, and reliable data integrity for all CCTV footage and metadata.

- **Gowtham Roy**
  **Role:** Backend Developer
  - Designed and built the overarching backend connectivity.
  - Managed data routing, API development, and subsystem integration handling.

- **Anson Antony**
  **Role:** Integration Specialist / Systems Engineer
  - Combined all individual modules (Frontend, Backend, Blockchain, ML) together.
  - Orchestrated the final architecture to ensure all works operate smoothly and efficiently as a single, cohesive system.
