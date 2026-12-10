// En développement, /api/** est envoyé à l'API Gateway (jamais directement à un microservice).
// GATEWAY_URL vient de Pharmap-demo (port choisi au démarrage) ; par défaut http://localhost:8080.
module.exports = {
  '/api': {
    target: process.env.GATEWAY_URL || 'http://localhost:8080',
    secure: false,
    changeOrigin: true,
    logLevel: 'warn',
  },
};
