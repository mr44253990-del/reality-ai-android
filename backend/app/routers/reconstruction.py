"""Reconstruction job queue.

POST /reconstruction/jobs creates a job with status QUEUED.
GET  /reconstruction/jobs/{id} returns its status.
POST /reconstruction/jobs/{id}/start returns 501: actual photogrammetry
needs a cloud GPU worker, which is not provisioned. No fake mesh output.
"""

from fastapi import APIRouter, HTTPException

from ..store import STORE, CreateJobRequest, ReconstructionJob

router = APIRouter(prefix="/reconstruction", tags=["reconstruction"])


@router.post("/jobs", response_model=ReconstructionJob, status_code=201)
def create_job(request: CreateJobRequest) -> ReconstructionJob:
    return STORE.create(request)


@router.get("/jobs/{job_id}", response_model=ReconstructionJob)
def get_job(job_id: str) -> ReconstructionJob:
    job = STORE.get(job_id)
    if job is None:
        raise HTTPException(status_code=404, detail="Job not found.")
    return job


@router.post("/jobs/{job_id}/start")
def start_job(job_id: str):
    job = STORE.get(job_id)
    if job is None:
        raise HTTPException(status_code=404, detail="Job not found.")
    raise HTTPException(
        status_code=501,
        detail=(
            "Reconstruction is not implemented: photogrammetry needs a cloud GPU worker, "
            "which is not provisioned. The job stays QUEUED and no mesh is produced."
        ),
    )
