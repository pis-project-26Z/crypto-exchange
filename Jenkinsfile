pipeline {
    agent none

    options {
        buildDiscarder(logRotator(numToKeepStr: '20'))
        // A new push to the same PR/branch cancels the build that's still running
        disableConcurrentBuilds(abortPrevious: true)
        timestamps()
    }

    parameters {
        booleanParam(name: 'RELEASE_PATCH', defaultValue: false,
            description: 'Only on release/X.Y: tag the next patch version (vX.Y.Z), publish it and deploy it to prod')
    }

    stages {
        // One version for the whole build (see README): a tagged commit is a release and goes to prod,
        // main is a snapshot for dev, everything else is only built and tested
        stage('Version') {
            options {
                timeout(time: 10, unit: 'MINUTES')
            }
            // The agent itself has git and a JDK; the build containers have no git
            agent any
            steps {
                sh 'git fetch --quiet --tags origin'
                script {
                    if (params.RELEASE_PATCH && env.BRANCH_NAME ==~ /release\/\d+\.\d+/) {
                        withCredentials([sshUserPrivateKey(credentialsId: 'app-repo-release-key', keyFileVariable: 'RELEASE_KEY')]) {
                            sh '''
                                export GIT_SSH_COMMAND="ssh -i $RELEASE_KEY -o IdentitiesOnly=yes -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=$WORKSPACE@tmp/known_hosts"
                                git remote set-url --push origin git@github.com:pis-project-26Z/crypto-exchange.git
                                git config user.name 'Jenkins'
                                git config user.email 'jenkins@pis06'
                                cd backend && ./gradlew --no-daemon --quiet createPatchRelease
                            '''
                        }
                    }
                    env.APP_VERSION = sh(script: 'cd backend && ./gradlew --no-daemon --quiet printVersion', returnStdout: true).trim()
                    env.DEPLOY_TO = !env.APP_VERSION.contains('SNAPSHOT') ? 'prod' : (env.BRANCH_NAME == 'main' ? 'dev' : '')
                    currentBuild.displayName = "#${env.BUILD_NUMBER} ${env.APP_VERSION}"
                    currentBuild.description = env.DEPLOY_TO ? "deploys to ${env.DEPLOY_TO}" : 'build only'
                }
            }
        }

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
            // A release is a commit that was already analysed before it was tagged
            when {
                expression { env.DEPLOY_TO != 'prod' }
            }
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
                 // Only releases: a snapshot in maven-releases could never be replaced
                 when {
                     expression { env.DEPLOY_TO == 'prod' }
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

        // main goes to dev, releases go to prod; both become Docker images in Nexus first
        stage('Deliver') {
            when {
                expression { env.DEPLOY_TO in ['dev', 'prod'] }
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
                            echo "$NEXUS_PSW" | docker login "$REGISTRY" --username "$NEXUS_USR" --password-stdin
                            for app in backend frontend; do
                                docker build --tag "$REGISTRY/crypto-exchange/$app:$APP_VERSION" "$app"
                                docker push "$REGISTRY/crypto-exchange/$app:$APP_VERSION"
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
                expression { env.DEPLOY_TO in ['dev', 'prod'] }
            }
            options {
                timeout(time: 5, unit: 'MINUTES')
            }
            // The agent itself has git and ssh, which the docker:cli image lacks
            agent any
            steps {
                withCredentials([sshUserPrivateKey(credentialsId: 'infra-repo-deploy-key', keyFileVariable: 'DEPLOY_KEY')]) {
                    sh '''
                        export GIT_SSH_COMMAND="ssh -i $DEPLOY_KEY -o IdentitiesOnly=yes -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=$WORKSPACE/.known_hosts"
                        rm -rf infra
                        git clone --quiet git@github.com:pis-project-26Z/crypto-exchange-infra.git infra
                        cd infra
                        git config user.name 'Jenkins'
                        git config user.email 'jenkins@pis06'
                        sed -i "s/^IMAGE_TAG=.*/IMAGE_TAG=$APP_VERSION/" "apps/crypto-exchange/$DEPLOY_TO.env"
                        if git diff --quiet; then
                            echo "$DEPLOY_TO already runs $APP_VERSION"
                            exit 0
                        fi
                        git commit --quiet --all --message "[deploy]: crypto-exchange $DEPLOY_TO $APP_VERSION"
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
