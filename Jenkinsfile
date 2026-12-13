pipeline {
    agent none

    options {
        buildDiscarder(logRotator(numToKeepStr: '20'))
        // A new push to the same PR/branch cancels the build that's still running
        disableConcurrentBuilds(abortPrevious: true)
        timestamps()
    }

    stages {
        stage('Build') {
            parallel {
                stage('Backend') {
                    options {
                        timeout(time: 30, unit: 'MINUTES')
                    }
                    agent {
                        docker {
                            image 'eclipse-temurin:25-jdk'
                            // Tests start PostgreSQL with Testcontainers, so the build needs the host's Docker socket;
                            // 110 is the docker group that owns the socket on the CI VM
                            args '-v /var/run/docker.sock:/var/run/docker.sock --group-add 110'
                        }
                    }
                    environment {
                        // The container has no writable $HOME, so keep Gradle's cache in the workspace
                        GRADLE_USER_HOME = "${WORKSPACE}/.gradle-home"
                    }
                    steps {
                        dir('backend') {
                            sh './gradlew build --no-daemon'
                        }
                        stash name: 'backend-sonar', includes: 'backend/build/classes/java/main/**,backend/build/reports/jacoco/test/jacocoTestReport.xml'
                        stash name: 'backend-jar', includes: 'backend/build/libs/cryptoexchange.jar'
                    }
                    post {
                        always {
                            junit allowEmptyResults: true, testResults: 'backend/build/test-results/test/*.xml'
                            archiveArtifacts artifacts: 'backend/build/reports/tests/**,backend/build/reports/jacoco/**', allowEmptyArchive: true
                        }
                        success {
                            script {
                                if (env.BRANCH_NAME == 'main') {
                                    archiveArtifacts artifacts: 'backend/build/libs/*.jar', fingerprint: true
                                }
                            }
                        }
                    }
                }

                stage('Frontend') {
                    options {
                        timeout(time: 30, unit: 'MINUTES')
                    }
                    agent {
                        docker { image 'node:26-alpine' }
                    }
                    environment {
                        npm_config_cache = "${WORKSPACE}/.npm-cache"
                    }
                    steps {
                        dir('frontend') {
                            sh 'npm ci --ignore-scripts'
                            sh 'npm run lint'
                            sh 'npm run test:coverage'
                            sh 'npm run build'
                        }
                        stash name: 'frontend-sonar', includes: 'frontend/coverage/lcov.info'
                        stash name: 'frontend-dist', includes: 'frontend/dist/**'
                    }
                    post {
                        always {
                            junit allowEmptyResults: true, testResults: 'frontend/test-results/junit.xml'
                            archiveArtifacts artifacts: 'frontend/coverage/**,frontend/test-results/**', allowEmptyArchive: true
                        }
                        success {
                            script {
                                if (env.BRANCH_NAME == 'main') {
                                    archiveArtifacts artifacts: 'frontend/dist/**', fingerprint: true
                                }
                            }
                        }
                    }
                }
            }
        }

        stage('Sonar') {
            options {
                timeout(time: 15, unit: 'MINUTES')
            }
            agent {
                docker {
                    image 'sonarsource/sonar-scanner-cli:12.4'
                    // The image's entrypoint would run the scanner straight away; we call it ourselves
                    args '--entrypoint='
                }
            }
            environment {
                SONAR_TOKEN = credentials('sonar-token')
                SONAR_HOST_URL = 'https://sonarcloud.io'
            }
            steps {
                unstash 'backend-sonar'
                unstash 'frontend-sonar'
                script {
                    // Tell Sonar whether this is a PR or a branch, so it compares against the right base
                    def target = env.CHANGE_ID
                        ? "-Dsonar.pullrequest.key=${env.CHANGE_ID} -Dsonar.pullrequest.branch=${env.CHANGE_BRANCH} -Dsonar.pullrequest.base=${env.CHANGE_TARGET}"
                        : "-Dsonar.branch.name=${env.BRANCH_NAME}"
                    sh "sonar-scanner ${target}"
                }
            }
        }
        stage('Publish to Nexus') {
                 when {
                     branch 'main'
                 }
                 options {
                     timeout(time: 15, unit: 'MINUTES')
                 }
                 agent {
                     docker {
                         image 'eclipse-temurin:25-jdk'
                         args '--network devops-net'
                     }
                 }
                 environment {
                     GRADLE_USER_HOME = "${WORKSPACE}/.gradle-home"
                     NEXUS_URL = 'http://nexus:8081'
                 }
                 steps {
                     withCredentials([usernamePassword(credentialsId: 'nexus-creds', usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASS')]) {
                         dir('backend') {
                             sh './gradlew publish --no-daemon'
                         }
                     }
                 }
             }

        // Every new version on main becomes Docker images in Nexus and then runs on the CI VM
        stage('Deliver') {
            when {
                branch 'main'
            }
            options {
                timeout(time: 20, unit: 'MINUTES')
            }
            agent {
                docker {
                    // Has the compose and buildx plugins that the agent itself lacks; works on the host's Docker,
                    // like the Backend stage (110 is the docker group on the CI VM)
                    image 'docker:29-cli'
                    args '--entrypoint= -v /var/run/docker.sock:/var/run/docker.sock --group-add 110'
                }
            }
            environment {
                // The container has no writable $HOME for docker login
                DOCKER_CONFIG = "${WORKSPACE}/.docker"
                // 127.0.0.1 is the VM itself, and Docker trusts a registry there without HTTPS
                REGISTRY = '127.0.0.1:8082'
                NEXUS = credentials('nexus-creds')
            }
            stages {
                stage('Images') {
                    steps {
                        unstash 'backend-jar'
                        unstash 'frontend-dist'
                        sh '''
                            IMAGE_TAG=$(echo "$GIT_COMMIT" | cut -c1-7)
                            echo "$NEXUS_PSW" | docker login "$REGISTRY" --username "$NEXUS_USR" --password-stdin
                            for app in backend frontend; do
                                docker build --tag "$REGISTRY/crypto-exchange/$app:$IMAGE_TAG" --tag "$REGISTRY/crypto-exchange/$app:latest" "$app"
                                docker push --all-tags "$REGISTRY/crypto-exchange/$app"
                            done
                        '''
                    }
                }
            }
        }

        // GitOps: the infrastructure repository decides what runs on the VM, so a new version is a commit there.
        // Its pipeline then deploys it. The deploy key is the only actor allowed to push there without review.
        stage('Release') {
            when {
                branch 'main'
            }
            options {
                timeout(time: 5, unit: 'MINUTES')
            }
            // The agent itself has git and ssh, which the docker:cli image lacks
            agent any
            steps {
                withCredentials([sshUserPrivateKey(credentialsId: 'infra-repo-deploy-key', keyFileVariable: 'DEPLOY_KEY')]) {
                    sh '''
                        IMAGE_TAG=$(echo "$GIT_COMMIT" | cut -c1-7)
                        export GIT_SSH_COMMAND="ssh -i $DEPLOY_KEY -o IdentitiesOnly=yes -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=$WORKSPACE/.known_hosts"
                        rm -rf infra
                        git clone --quiet git@github.com:pis-project-26Z/crypto-exchange-infra.git infra
                        cd infra
                        git config user.name 'Jenkins'
                        git config user.email 'jenkins@pis06'
                        echo "IMAGE_TAG=$IMAGE_TAG" > apps/crypto-exchange/version.env
                        if git diff --quiet; then
                            echo "The infrastructure repository already runs $IMAGE_TAG"
                            exit 0
                        fi
                        git commit --quiet --all --message "[deploy]: crypto-exchange $IMAGE_TAG"
                        # Someone may have changed the infrastructure repository meanwhile; put this commit on top and retry
                        for attempt in 1 2 3; do
                            git push --quiet origin HEAD:main && exit 0
                            git pull --quiet --rebase origin main
                        done
                        echo "Could not push the new version to the infrastructure repository"
                        exit 1
                    '''
                }
            }
        }
    }
}
