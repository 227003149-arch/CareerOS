package com.careeros.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class RequestLimits extends OncePerRequestFilter {
    private final Map<String,Integer> counts = new HashMap<>();
    private long window;

    synchronized boolean allowed(String key, int limit) {
        long minute = System.currentTimeMillis()/60000;
        if (window!=minute) {
            counts.clear();
            window=minute;
        }
        if (counts.size()>=10000 && !counts.containsKey(key)) return false;
        return counts.merge(key,1,Integer::sum)<=limit;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException,IOException {
        String path=req.getServletPath();
        if (path.startsWith("/api/v1/") && !"GET".equals(req.getMethod())) {
            boolean upload = "/api/v1/resumes".equals(path) && "POST".equals(req.getMethod())
                && req.getContentType()!=null && req.getContentType().startsWith("multipart/form-data");
            if (req.getContentLengthLong()>(upload ? 2162688 : 220000) || req.getHeader("Transfer-Encoding")!=null) {
                res.setStatus(413);
                return;
            }
            boolean sensitive=path.endsWith("/login") || path.endsWith("/me") || path.startsWith("/api/v1/me/");
            if (!allowed(req.getRemoteAddr(),90) || (sensitive && !allowed(req.getRemoteAddr()+":password",20))) {
                res.setStatus(429);
                res.setHeader("Retry-After","60");
                return;
            }
        }
        chain.doFilter(req,res);
    }
}
