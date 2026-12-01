module.exports = { '/api/**': { target:process.env.CLAIMS_API || 'http://127.0.0.1:8080', changeOrigin:true } };
