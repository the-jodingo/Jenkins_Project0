// Pizza Shop CI/CD pipeline
//
// Build -> test -> (optional) SonarQube quality gate -> Docker image -> Trivy scan
// -> push -> (optional) Ansible deploy to EC2 -> smoke test.
//
// Jenkins setup (see README, "Set up Jenkins"):
//   Tools:        JDK named 'jdk-17', Maven named 'maven-3'
//   Credentials:  'dockerhub-creds' (username + password/token)
//                 'ec2-ssh-key'     (SSH private key for the target server)
//                 'ansible-inventory' (secret file: your inventory.ini)
//   Optional:     SonarQube server named 'sonarqube' (SonarQube Scanner plugin)
//   The agent needs Docker and Ansible installed.

pipeline {
    agent any

    tools {
        jdk 'jdk-17'
        maven 'maven-3'
    }

    parameters {
        string(name: 'DOCKERHUB_USER', defaultValue: 'your-dockerhub-username', description: 'Docker Hub account that owns the image')
        booleanParam(name: 'RUN_SONAR', defaultValue: false, description: 'Run SonarQube analysis and wait for the quality gate')
        booleanParam(name: 'PUSH_IMAGE', defaultValue: false, description: 'Push the image to Docker Hub')
        booleanParam(name: 'DEPLOY', defaultValue: false, description: 'Deploy to the EC2 server with Ansible (needs PUSH_IMAGE)')
        string(name: 'APP_URL', defaultValue: 'http://localhost:8080', description: 'Base URL for the smoke test after deploy')
    }

    environment {
        IMAGE_NAME = "${params.DOCKERHUB_USER}/pizza-shop"
        IMAGE_TAG  = "${env.BUILD_NUMBER}"
    }

    options {
        timestamps()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    stages {
        stage('Checkout') {
            steps {
                deleteDir()
                checkout scm
            }
        }

        stage('Build and test') {
            steps {
                sh 'mvn -B clean verify'
            }
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                }
                success {
                    archiveArtifacts artifacts: 'target/pizza-shop.war', fingerprint: true
                }
            }
        }

        stage('SonarQube analysis') {
            when { expression { params.RUN_SONAR } }
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh 'mvn -B sonar:sonar -Dsonar.projectKey=pizza-shop'
                }
            }
        }

        stage('Quality gate') {
            when { expression { params.RUN_SONAR } }
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('Docker image') {
            steps {
                sh 'docker build -t "$IMAGE_NAME:$IMAGE_TAG" -t "$IMAGE_NAME:latest" .'
            }
        }

        stage('Trivy scan') {
            steps {
                // Fails the build on any CRITICAL vulnerability that has a fix available.
                sh '''
                    docker run --rm \
                      -v /var/run/docker.sock:/var/run/docker.sock \
                      aquasec/trivy:latest image \
                      --exit-code 1 --severity CRITICAL --ignore-unfixed --no-progress \
                      "$IMAGE_NAME:$IMAGE_TAG"
                '''
            }
        }

        stage('Push image') {
            when { expression { params.PUSH_IMAGE } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-creds', usernameVariable: 'DH_USER', passwordVariable: 'DH_TOKEN')]) {
                    sh '''
                        echo "$DH_TOKEN" | docker login -u "$DH_USER" --password-stdin
                        docker push "$IMAGE_NAME:$IMAGE_TAG"
                        docker push "$IMAGE_NAME:latest"
                    '''
                }
            }
            post {
                always {
                    sh 'docker logout || true'
                }
            }
        }

        stage('Deploy with Ansible') {
            when { expression { params.DEPLOY && params.PUSH_IMAGE } }
            steps {
                withCredentials([
                    sshUserPrivateKey(credentialsId: 'ec2-ssh-key', keyFileVariable: 'SSH_KEY', usernameVariable: 'SSH_USER'),
                    file(credentialsId: 'ansible-inventory', variable: 'INVENTORY')
                ]) {
                    sh '''
                        ansible-galaxy collection install -r ansible/requirements.yml
                        ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook \
                          -i "$INVENTORY" --private-key "$SSH_KEY" -u "$SSH_USER" \
                          ansible/deploy.yml \
                          -e image_repo="$IMAGE_NAME" -e image_tag="$IMAGE_TAG"
                    '''
                }
            }
        }

        stage('Smoke test') {
            when { expression { params.DEPLOY && params.PUSH_IMAGE } }
            steps {
                // curl -f exits non-zero on any HTTP error, so a bad deploy fails the build.
                sh '''
                    for i in $(seq 1 12); do
                      if curl -fsS "$APP_URL/health" && curl -fsS "$APP_URL/api/pizzas" > /dev/null; then
                        echo "Smoke test passed"; exit 0
                      fi
                      echo "Not ready yet (attempt $i)"; sleep 5
                    done
                    echo "Smoke test failed: see docs/RUNBOOK-rollback.md" >&2
                    exit 1
                '''
            }
        }
    }

    post {
        success {
            echo "Built ${env.IMAGE_NAME}:${env.IMAGE_TAG}"
        }
        failure {
            echo 'Pipeline failed. If the deploy stage ran, follow docs/RUNBOOK-rollback.md.'
        }
        always {
            cleanWs()
        }
    }
}
