# Pizza Shop CI/CD with Jenkins

A Java web app (Servlets, Maven WAR, Tomcat 9) with a Jenkins pipeline that
builds it, tests it, checks code quality, packages it as a Docker image, scans
the image for vulnerabilities, pushes it to Docker Hub, deploys it to an EC2
server with Ansible, and smoke-tests the result. A runbook covers rollback.

The app itself is small on purpose: a landing page, a cart in the browser, a
JSON menu API at `/api/pizzas`, and a health check at `/health`. The point is
the delivery pipeline around it.

## Architecture

### Pipeline

```mermaid
flowchart LR
    gh["GitHub<br/>Jenkins_Project0"] --> co["Checkout"]
    subgraph jenkins["Jenkins pipeline (Jenkinsfile)"]
        co --> bt["Build and test<br/>mvn clean verify<br/>JUnit 5 + JaCoCo"]
        bt --> sq["SonarQube analysis<br/>+ quality gate<br/>(optional)"]
        sq --> img["Docker image<br/>multi-stage build"]
        img --> tv["Trivy scan<br/>fail on CRITICAL"]
        tv --> push["Push to Docker Hub<br/>tag = build number"]
        push --> dep["Deploy with Ansible<br/>(optional)"]
        dep --> smoke["Smoke test<br/>/health and /api/pizzas"]
    end
    push --> hub[("Docker Hub<br/>pizza-shop:N")]
    dep --> ec2["EC2 server<br/>Ubuntu + Docker"]
    hub -. "docker pull" .-> ec2
    smoke -- "fails" --> rb["Rollback runbook<br/>ansible/rollback.yml"]
```

### Runtime

```mermaid
flowchart LR
    user["Browser"] -- "HTTP :80" --> sg["Security group<br/>80 from anywhere<br/>22 from your IP only"]
    subgraph ec2["EC2: Ubuntu 24.04"]
        sg --> docker["Docker"]
        docker --> ctr["pizza-shop container<br/>Tomcat 9, JDK 17<br/>non-root user, port 8080"]
        state["/opt/pizza-shop<br/>current-tag<br/>previous-tag"]
    end
    ctr --> page["/  landing page"]
    ctr --> api["/api/pizzas  JSON menu"]
    ctr --> health["/health  status ok"]
```

## Project structure

```text
Jenkins_Project0/
├── Jenkinsfile                 # the pipeline
├── Dockerfile                  # Maven build stage -> Tomcat runtime stage (non-root)
├── docker-compose.yml          # run the image locally
├── pom.xml                     # Java 17, JUnit 5, Mockito, JaCoCo, WAR packaging
├── src/main/java/com/pizzashop/
│   ├── Pizza.java              # menu item (record, validates name and price)
│   ├── MenuService.java        # the menu, kept apart from the servlet for testing
│   ├── PizzaServlet.java       # GET /api/pizzas
│   └── HealthServlet.java      # GET /health
├── src/main/webapp/            # index.jsp, style.css, script.js (cart)
├── src/test/java/com/pizzashop/
│   ├── MenuServiceTest.java
│   └── PizzaServletTest.java
├── ansible/
│   ├── deploy.yml              # install Docker, save previous tag, run new tag, wait for /health
│   ├── rollback.yml            # run the previous tag, wait for /health
│   ├── requirements.yml        # community.docker collection
│   └── inventory.ini.example
├── docs/RUNBOOK-rollback.md
└── screenshots/                # proof of each stage (see screenshots/README.md)
```

## Step-by-step guide

### Part 1: Run it on your laptop

**1. Install the tools.** Java 17, Maven 3.9, and Docker Desktop.

```bash
java -version    # 17 or newer
mvn -version
docker info
```

**2. Build and run the tests.**

```bash
git clone https://github.com/the-jodingo/Jenkins_Project0.git
cd Jenkins_Project0
mvn -B clean verify
```

Expect `Tests run: 7, Failures: 0`. The WAR is `target/pizza-shop.war`, and the
coverage report is `target/site/jacoco/index.html`.

**3. Run the container.**

```bash
docker compose up --build -d
curl http://localhost:8080/health        # {"status":"ok"}
curl http://localhost:8080/api/pizzas    # the menu as JSON
```

Open <http://localhost:8080> in a browser. Stop it with `docker compose down`.

### Part 2: Set up Jenkins

**4. Plugins.** In *Manage Jenkins → Plugins*, install: Pipeline, Git,
JUnit, Credentials Binding, SSH Credentials, Timestamper, Workspace Cleanup,
and (only for Part 4) SonarQube Scanner.

**5. Tools.** In *Manage Jenkins → Tools*, add:

| Tool | Name (must match the Jenkinsfile) |
|---|---|
| JDK 17 | `jdk-17` |
| Maven 3.9 | `maven-3` |

The Jenkins agent also needs `docker` (and for Part 3, `ansible`) on its PATH.
Run `docker ps` as the Jenkins user to check.

**6. Credentials.** In *Manage Jenkins → Credentials*, add:

| ID | Type | Value |
|---|---|---|
| `dockerhub-creds` | Username with password | Your Docker Hub user and an access token |
| `ec2-ssh-key` | SSH username with private key | User `ubuntu` and your EC2 key pair (Part 3) |
| `ansible-inventory` | Secret file | Your `inventory.ini` (Part 3) |

**7. Create the job.** *New Item → Pipeline*. Under *Pipeline*, choose
*Pipeline script from SCM*, Git, this repo's URL, branch `*/master`, script
path `Jenkinsfile`.

**8. First run.** Click *Build with Parameters*, set `DOCKERHUB_USER` to your
Docker Hub name, and leave the other boxes unticked. Expect these stages to
pass: Checkout, Build and test, Docker image, Trivy scan.

**9. Push the image.** Run again with `PUSH_IMAGE` ticked. Check Docker Hub
for `pizza-shop` with a tag equal to the build number.

### Part 3: Deploy to EC2 with Ansible

**10. Launch the server.** In the EC2 console, launch an Ubuntu 24.04
`t3.micro` with your key pair. Security group: SSH (22) from *My IP* only,
HTTP (80) from anywhere.

**11. Write the inventory.**

```bash
cp ansible/inventory.ini.example ansible/inventory.ini
# put the server's public IP in ansible_host
```

`inventory.ini` is git-ignored. Upload the same file to Jenkins as the
`ansible-inventory` credential.

**12. Test the playbook from your laptop.**

```bash
cd ansible
ansible-galaxy collection install -r requirements.yml
ansible-playbook -i inventory.ini deploy.yml --private-key ~/.ssh/<your-key>.pem \
  -e image_repo=<dockerhub-user>/pizza-shop -e image_tag=<build-number>
curl http://<server-ip>/health
```

**13. Deploy from Jenkins.** Build with `PUSH_IMAGE`, `DEPLOY` ticked and
`APP_URL` set to `http://<server-ip>`. The smoke test fails the build if
`/health` or `/api/pizzas` does not answer.

**14. Practice a rollback.** Follow [docs/RUNBOOK-rollback.md](docs/RUNBOOK-rollback.md)
once while nothing is broken, so you know it works.

### Part 4: Add the SonarQube quality gate (optional)

**15. Start SonarQube locally.**

```bash
docker run -d --name sonarqube -p 9000:9000 sonarqube:lts-community
```

Open <http://localhost:9000>, sign in as `admin` / `admin`, change the
password, and create a token.

**16. Connect Jenkins.** In *Manage Jenkins → System → SonarQube servers*, add
a server named `sonarqube`, URL `http://<sonarqube-host>:9000`, and the token
as a Secret text credential. In SonarQube, add a webhook to
`http://<jenkins-host>:8080/sonarqube-webhook/` so the quality gate result
reaches Jenkins.

**17. Run with `RUN_SONAR` ticked.** The build stops if the quality gate fails.

### Part 5: Save proof and clean up

**18. Screenshots.** Capture the list in [screenshots/README.md](screenshots/README.md).

**19. Clean up.** Terminate the EC2 instance, and stop SonarQube with
`docker rm -f sonarqube`.

## Troubleshooting

| Problem | Cause and fix |
|---|---|
| `Tool type "jdk" does not have an install of "jdk-17"` | The tool name in *Manage Jenkins → Tools* must be exactly `jdk-17` (and `maven-3`) |
| `permission denied ... /var/run/docker.sock` | Add the Jenkins user to the `docker` group and restart Jenkins |
| Trivy stage fails | A CRITICAL CVE with a fix exists in the base image. Rebuild to get the patched base image, or update the `FROM` tags |
| Quality gate waits forever | The SonarQube webhook to Jenkins is missing or wrong |
| Smoke test fails after deploy | Check port 80 in the security group, then follow the rollback runbook |

## Interview talking points

- **Why tag images with the build number, not only `latest`?** A rollback needs
  an exact, immutable tag to go back to.
- **Why does the smoke test use `curl -f`?** It turns any HTTP error into a
  non-zero exit code, so a broken deploy fails the build.
- **Why save `previous-tag` on the server?** The rollback does not depend on
  Jenkins being up or on anyone remembering the last good build.
- **Why is the menu in `MenuService`, not in the servlet?** Logic outside the
  servlet can be unit-tested without a container.

## License

MIT — see [LICENSE](LICENSE).
