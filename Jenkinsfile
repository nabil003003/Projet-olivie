pipeline {
    agent any

    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
    }

    // Lance le pipeline a chaque push (webhook GitHub)
    triggers {
        githubPush()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        // Un service a la fois pour limiter la memoire utilisee
        stage('Build Java services') {
            steps {
                script {
                    def services = [
                        'eureka-server',
                        'api-gateway',
                        'plant-image-service',
                        'disease-diagnosis-service',
                        'agronomist-review-service',
                        'plant-health-alert-service'
                    ]
                    for (service in services) {
                        sh "docker build -f Dockerfile.service --build-arg SERVICE_NAME=${service} -t olv2-platform-${service} ."
                    }
                }
            }
        }

        stage('Build inference worker') {
            steps {
                sh 'docker build -t olv2-platform-disease-inference-worker ./disease-inference-worker'
            }
        }

        stage('Build frontend') {
            steps {
                sh 'docker build -t olv2-platform-frontend ./frontend'
            }
        }
    }

    post {
        success {
            echo 'Build OLV-2 : OK'
        }
        failure {
            echo 'Build OLV-2 : ECHEC'
        }
    }
}
